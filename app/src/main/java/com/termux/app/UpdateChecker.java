package com.termux.app;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Manual "Check for updates" lookup against this fork's latest GitHub release.
 *
 * <p>Manual only, by design: nothing here polls in the background or installs anything.
 * The caller runs {@link #check(String)} on a background thread when the user taps
 * the About screen row, then shows the result; a newer release is opened in the
 * browser, never downloaded into the app.</p>
 */
public final class UpdateChecker {

    public static final String LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/Bebebebebebeb-blip/termux-launcher-custom/releases/latest";
    public static final String RELEASES_PAGE_URL =
        "https://github.com/Bebebebebebeb-blip/termux-launcher-custom/releases";

    /** Cap on the release JSON kept in memory; the fields we read sit at the top level, early. */
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;
    private static final int TIMEOUT_MS = 8000;

    private UpdateChecker() {}

    public enum Status { UP_TO_DATE, UPDATE_AVAILABLE, UNAVAILABLE }

    /** One release as reported by the GitHub API. */
    public static final class Release {
        @NonNull public final String tag;
        @NonNull public final String name;
        @NonNull public final String url;

        public Release(@NonNull String tag, @NonNull String name, @NonNull String url) {
            this.tag = tag;
            this.name = name;
            this.url = url;
        }
    }

    /** The outcome of a check; the {@code latest*} fields are set unless UNAVAILABLE. */
    public static final class Result {
        @NonNull public final Status status;
        @Nullable public final String latestTag;
        @Nullable public final String releaseName;
        @Nullable public final String releaseUrl;

        private Result(@NonNull Status status, @Nullable Release release) {
            this.status = status;
            this.latestTag = release == null ? null : release.tag;
            this.releaseName = release == null ? null : release.name;
            this.releaseUrl = release == null ? null : release.url;
        }

        @NonNull public static Result unavailable() {
            return new Result(Status.UNAVAILABLE, null);
        }
    }

    /**
     * Compares two version strings by their dotted numeric core and returns
     * -1, 0 or 1 as {@code current} is older than, equal to or newer than {@code latest}.
     *
     * <p>A leading {@code v} is stripped, and everything from the first {@code +} or
     * {@code -} on is ignored: a dev build ({@code 1.3.0+dev.<sha>}) therefore compares
     * equal to the {@code v1.3.0} release it was built from, and is only told about a
     * release whose core version is strictly newer. Missing trailing components count
     * as zero, so {@code 1.3} equals {@code 1.3.0}. A component with no leading digits
     * counts as zero, and a null or empty version compares as all-zero.</p>
     */
    public static int compareVersions(@Nullable String current, @Nullable String latest) {
        BigInteger[] currentCore = numericCore(current);
        BigInteger[] latestCore = numericCore(latest);
        int length = Math.max(currentCore.length, latestCore.length);
        for (int i = 0; i < length; i++) {
            BigInteger a = i < currentCore.length ? currentCore[i] : BigInteger.ZERO;
            BigInteger b = i < latestCore.length ? latestCore[i] : BigInteger.ZERO;
            int compared = a.compareTo(b);
            if (compared != 0) return Integer.signum(compared);
        }
        return 0;
    }

    public static boolean isUpdateAvailable(@Nullable String current, @Nullable String latest) {
        return compareVersions(current, latest) < 0;
    }

    @NonNull
    private static BigInteger[] numericCore(@Nullable String version) {
        String value = version == null ? "" : version.trim();
        if (value.length() > 1 && (value.charAt(0) == 'v' || value.charAt(0) == 'V')
            && Character.isDigit(value.charAt(1))) {
            value = value.substring(1);
        }
        int end = value.length();
        int plus = value.indexOf('+');
        if (plus >= 0) end = Math.min(end, plus);
        int minus = value.indexOf('-');
        if (minus >= 0) end = Math.min(end, minus);
        String[] parts = value.substring(0, end).split("\\.", -1);
        BigInteger[] core = new BigInteger[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim();
            int digits = 0;
            while (digits < part.length() && Character.isDigit(part.charAt(digits))) digits++;
            core[i] = digits == 0 ? BigInteger.ZERO : new BigInteger(part.substring(0, digits));
        }
        return core;
    }

    /** Decides the status for an already-fetched release (or its absence). Pure; unit-tested. */
    @NonNull
    public static Result evaluate(@Nullable String currentVersion, @Nullable Release release) {
        if (release == null) return Result.unavailable();
        Status status = isUpdateAvailable(currentVersion, release.tag)
            ? Status.UPDATE_AVAILABLE : Status.UP_TO_DATE;
        return new Result(status, release);
    }

    /**
     * Runs one check: fetch the latest release, then {@link #evaluate}. Any network,
     * HTTP or parse failure yields UNAVAILABLE — callers show "couldn't check".
     * Blocking; call on a background thread.
     */
    @NonNull
    public static Result check(@Nullable String currentVersion) {
        return evaluate(currentVersion, fetchLatestRelease());
    }

    /** Fetches and parses the latest release, or null on any failure. Blocking. */
    @Nullable
    public static Release fetchLatestRelease() {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(LATEST_RELEASE_API_URL).openConnection();
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "TermuxLauncher-UpdateCheck");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            try (InputStream input = connection.getInputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while (body.size() <= MAX_RESPONSE_BYTES && (read = input.read(buffer)) != -1) {
                    body.write(buffer, 0, read);
                }
            }
            return parseLatestRelease(new String(body.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * Reads the top-level {@code tag_name}, {@code name} and {@code html_url} fields of a
     * GitHub release response. The first occurrence of each is the release's own — asset
     * entries carrying their own {@code name}/{@code url} come later in the document.
     * Returns null when there is no usable tag.
     */
    @Nullable
    public static Release parseLatestRelease(@Nullable String json) {
        if (json == null || json.isEmpty()) return null;
        String tag = extractJsonString(json, "tag_name");
        if (tag == null || tag.trim().isEmpty()) return null;
        tag = tag.trim();
        String name = extractJsonString(json, "name");
        if (name == null || name.trim().isEmpty()) name = tag;
        String url = extractJsonString(json, "html_url");
        if (url == null || url.trim().isEmpty()) url = RELEASES_PAGE_URL;
        return new Release(tag, name.trim(), url.trim());
    }

    /** Extracts one string field from a JSON object; null when absent or malformed. */
    @Nullable
    private static String extractJsonString(@NonNull String json, @NonNull String field) {
        String key = "\"" + field + "\"";
        int at = json.indexOf(key);
        if (at < 0) return null;
        int colon = json.indexOf(':', at + key.length());
        if (colon < 0) return null;
        int i = colon + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length() || json.charAt(i) != '"') return null;
        i++;
        StringBuilder value = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i++);
            if (c == '"') return value.toString();
            if (c != '\\') {
                value.append(c);
                continue;
            }
            if (i >= json.length()) return null;
            char escaped = json.charAt(i++);
            switch (escaped) {
                case '"': value.append('"'); break;
                case '\\': value.append('\\'); break;
                case '/': value.append('/'); break;
                case 'b': value.append('\b'); break;
                case 'f': value.append('\f'); break;
                case 'n': value.append('\n'); break;
                case 'r': value.append('\r'); break;
                case 't': value.append('\t'); break;
                case 'u':
                    if (i + 4 > json.length()) return null;
                    try {
                        value.append((char) Integer.parseInt(json.substring(i, i + 4), 16));
                    } catch (NumberFormatException e) {
                        return null;
                    }
                    i += 4;
                    break;
                default:
                    return null;
            }
        }
        return null;
    }
}
