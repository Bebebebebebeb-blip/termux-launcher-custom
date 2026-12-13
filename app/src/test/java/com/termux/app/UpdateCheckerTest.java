package com.termux.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pure version comparison, release parsing and decision making for
 * {@link UpdateChecker}. No network: {@code evaluate} is fed hand-built releases.
 */
public class UpdateCheckerTest {

    @Test
    public void equalVersionsCompareEqual() {
        assertEquals(0, UpdateChecker.compareVersions("1.3.0", "1.3.0"));
        assertEquals(0, UpdateChecker.compareVersions("1.3", "1.3.0"));
        assertEquals(0, UpdateChecker.compareVersions("1.3.0.0", "1.3.0"));
        assertEquals(0, UpdateChecker.compareVersions(null, null));
        assertEquals(0, UpdateChecker.compareVersions("", "0.0.0"));
    }

    @Test
    public void leadingVIsStripped() {
        assertEquals(0, UpdateChecker.compareVersions("1.3.0", "v1.3.0"));
        assertEquals(0, UpdateChecker.compareVersions("V1.3.0", "1.3.0"));
        assertEquals(-1, UpdateChecker.compareVersions("1.3.0", "v1.4.0"));
    }

    @Test
    public void newerCoreIsGreater() {
        assertEquals(-1, UpdateChecker.compareVersions("1.3.0", "1.3.1"));
        assertEquals(-1, UpdateChecker.compareVersions("1.3.0", "1.4.0"));
        assertEquals(-1, UpdateChecker.compareVersions("1.3.0", "2.0.0"));
        assertEquals(1, UpdateChecker.compareVersions("1.4.0", "1.3.9"));
        assertEquals(1, UpdateChecker.compareVersions("2.0.0", "1.99.99"));
        // Numeric, not lexicographic, per component.
        assertEquals(-1, UpdateChecker.compareVersions("1.9.0", "1.10.0"));
        assertEquals(1, UpdateChecker.compareVersions("1.10.0", "1.9.0"));
    }

    @Test
    public void devBuildSuffixComparesByCore() {
        // Documented choice: 1.3.0+dev.<sha> is the 1.3.0 core, equal to its own release.
        assertEquals(0, UpdateChecker.compareVersions("1.3.0+dev.1f26850", "v1.3.0"));
        assertEquals(0, UpdateChecker.compareVersions("1.3.0+dev.1f26850", "1.3.0"));
        assertEquals(-1, UpdateChecker.compareVersions("1.3.0+dev.1f26850", "v1.3.1"));
        assertEquals(1, UpdateChecker.compareVersions("1.4.0+dev.abc1234", "v1.3.0"));
    }

    @Test
    public void prereleaseSuffixComparesByCore() {
        assertEquals(0, UpdateChecker.compareVersions("1.3.0", "v1.3.0-rc1"));
        assertEquals(-1, UpdateChecker.compareVersions("1.2.9", "v1.3.0-rc1"));
    }

    @Test
    public void messyVersionsStillParse() {
        assertEquals(0, UpdateChecker.compareVersions(" 1.3.0 ", "v1.3.0"));
        assertEquals(-1, UpdateChecker.compareVersions(null, "1.0.0"));
        assertEquals(1, UpdateChecker.compareVersions("1.0.0", null));
        // A component's leading digits are its number.
        assertEquals(0, UpdateChecker.compareVersions("1.3a.0", "1.3.0"));
    }

    @Test
    public void updateAvailableFollowsTheComparison() {
        assertTrue(UpdateChecker.isUpdateAvailable("1.3.0", "v1.4.0"));
        assertFalse(UpdateChecker.isUpdateAvailable("1.3.0", "v1.3.0"));
        assertFalse(UpdateChecker.isUpdateAvailable("1.4.0+dev.abc", "v1.3.0"));
    }

    @Test
    public void parsesTopLevelReleaseFields() {
        String json = "{"
            + "\"url\":\"https://api.github.com/repos/x/y/releases/1\","
            + "\"tag_name\":\"v1.4.0\","
            + "\"name\":\"Termux Launcher 1.4.0\","
            + "\"html_url\":\"https://github.com/x/y/releases/tag/v1.4.0\","
            + "\"assets\":[{\"name\":\"app-arm64.apk\",\"browser_download_url\":\"https://example.com/a\"}]"
            + "}";
        UpdateChecker.Release release = UpdateChecker.parseLatestRelease(json);
        assertNotNull(release);
        assertEquals("v1.4.0", release.tag);
        // The release name, not the first asset's name further down the document.
        assertEquals("Termux Launcher 1.4.0", release.name);
        assertEquals("https://github.com/x/y/releases/tag/v1.4.0", release.url);
    }

    @Test
    public void parseFallsBackToTagAndReleasesPage() {
        UpdateChecker.Release release = UpdateChecker.parseLatestRelease("{\"tag_name\":\"v2.0.0\"}");
        assertNotNull(release);
        assertEquals("v2.0.0", release.name);
        assertEquals(UpdateChecker.RELEASES_PAGE_URL, release.url);
    }

    @Test
    public void parseUnescapesJsonStrings() {
        String json = "{\"tag_name\":\"v1.0.0\",\"name\":\"A \\\"quoted\\\" \\/ name\",\"html_url\":\"https://example.com/a\\nb\"}";
        UpdateChecker.Release release = UpdateChecker.parseLatestRelease(json);
        assertNotNull(release);
        assertEquals("A \"quoted\" / name", release.name);
        assertEquals("https://example.com/a\nb", release.url);
    }

    @Test
    public void parseRejectsMissingTag() {
        assertNull(UpdateChecker.parseLatestRelease(null));
        assertNull(UpdateChecker.parseLatestRelease(""));
        assertNull(UpdateChecker.parseLatestRelease("{}"));
        assertNull(UpdateChecker.parseLatestRelease("{\"name\":\"no tag here\"}"));
        assertNull(UpdateChecker.parseLatestRelease("not json"));
        assertNull(UpdateChecker.parseLatestRelease("{\"tag_name\":42}"));
    }

    @Test
    public void evaluateReportsEachOutcome() {
        UpdateChecker.Release newer = new UpdateChecker.Release("v1.4.0", "Release 1.4.0", "https://example.com/r");
        UpdateChecker.Result available = UpdateChecker.evaluate("1.3.0", newer);
        assertEquals(UpdateChecker.Status.UPDATE_AVAILABLE, available.status);
        assertEquals("v1.4.0", available.latestTag);
        assertEquals("Release 1.4.0", available.releaseName);
        assertEquals("https://example.com/r", available.releaseUrl);

        UpdateChecker.Result upToDate = UpdateChecker.evaluate("1.4.0", newer);
        assertEquals(UpdateChecker.Status.UP_TO_DATE, upToDate.status);
        assertEquals("v1.4.0", upToDate.latestTag);

        // A dev build of the same core as the latest release is up to date.
        UpdateChecker.Result devOfLatest = UpdateChecker.evaluate("1.4.0+dev.abc1234", newer);
        assertEquals(UpdateChecker.Status.UP_TO_DATE, devOfLatest.status);

        UpdateChecker.Result unavailable = UpdateChecker.evaluate("1.4.0", null);
        assertEquals(UpdateChecker.Status.UNAVAILABLE, unavailable.status);
        assertNull(unavailable.latestTag);
        assertNull(unavailable.releaseUrl);
    }
}
