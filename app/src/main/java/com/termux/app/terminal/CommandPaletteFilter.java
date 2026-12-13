package com.termux.app.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.launcherctl.LauncherToolRegistry;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Search and ranking for the command palette.
 *
 * <p>Deliberately free of Android types so the ranking is unit-testable: the
 * caller resolves localized strings and availability, this class only orders the
 * result. The tiers mirror the launcher's own app-search behavior (exact, prefix,
 * word prefix, substring, then a fuzzy subsequence pass) rather than reusing
 * {@code LauncherRankingEngine}, which is typed to app entries.
 */
public final class CommandPaletteFilter {

    /**
     * Score tiers, highest first. Every title tier — including the subsequence pass — outranks
     * every non-title tier, so what the row actually says decides the order before its id,
     * category, description or shortcut get a vote.
     *
     * <p>This is also the one scale app and contact rows are placed on, so a search ranks all three
     * sources in a single list ({@link CommandPaletteRanking}).
     */
    static final int SCORE_EXACT_TITLE = 100;
    static final int SCORE_TITLE_PREFIX = 90;
    static final int SCORE_WORD_PREFIX = 80;
    static final int SCORE_TITLE_SUBSTRING = 70;
    static final int SCORE_TITLE_SUBSEQUENCE = 65;
    static final int SCORE_ID_SUBSTRING = 60;
    static final int SCORE_CATEGORY_MATCH = 50;
    static final int SCORE_TEXT_MATCH = 45;
    static final int SCORE_NONE = 0;

    /** Fuzzy subsequence matching needs at least this many characters to be useful. */
    private static final int FUZZY_MIN_QUERY_LENGTH = 2;

    /** One palette row. Strings arrive already localized. */
    public static final class Entry {
        public final String toolName;
        public final String title;
        public final String subtitle;
        public final String category;
        public final List<String> bindings;
        public final boolean enabled;
        @Nullable public final String disabledReason;
        public final boolean requiresConfirmation;
        public final LauncherToolRegistry.ToolRisk risk;
        /**
         * Arguments this row supplies to its tool, or {@code null} for the
         * argument-free tool rows. This is what lets one tool back many rows —
         * every app row runs {@code app.launch} with its own query.
         */
        @Nullable public final JSONObject arguments;
        /**
         * Schema property this row still has to collect before it can run, or {@code null}
         * when the row is ready to go. A free-text property puts the palette in argument
         * mode; one with {@link #argumentChoices} pushes a submenu instead.
         */
        @Nullable public final String argumentName;
        /** Allowed values for {@link #argumentName}, or {@code null} for free text. */
        @Nullable public final List<String> argumentChoices;
        /**
         * Key the host resolves row artwork with — an app's stable id — or {@code null} for the
         * rows the ledger draws as text alone. A key rather than a {@code Drawable} so this class
         * stays free of Android types.
         */
        @Nullable public final String iconKey;
        /**
         * The row's title in the other supported language, when it has one. The palette is typed
         * in either language whichever the interface wears — "paste" finds Вставить and
         * "вставить" finds Paste — so the filter scores aliases exactly as it scores titles.
         */
        @NonNull public final List<String> aliases;

        public Entry(
            @NonNull String toolName,
            @NonNull String title,
            @NonNull String subtitle,
            @NonNull String category,
            @NonNull List<String> bindings,
            boolean enabled,
            @Nullable String disabledReason,
            boolean requiresConfirmation,
            @NonNull LauncherToolRegistry.ToolRisk risk
        ) {
            this(toolName, title, subtitle, category, bindings, enabled, disabledReason,
                requiresConfirmation, risk, null);
        }

        public Entry(
            @NonNull String toolName,
            @NonNull String title,
            @NonNull String subtitle,
            @NonNull String category,
            @NonNull List<String> bindings,
            boolean enabled,
            @Nullable String disabledReason,
            boolean requiresConfirmation,
            @NonNull LauncherToolRegistry.ToolRisk risk,
            @Nullable JSONObject arguments
        ) {
            this(toolName, title, subtitle, category, bindings, enabled, disabledReason,
                requiresConfirmation, risk, arguments, null, null);
        }

        public Entry(
            @NonNull String toolName,
            @NonNull String title,
            @NonNull String subtitle,
            @NonNull String category,
            @NonNull List<String> bindings,
            boolean enabled,
            @Nullable String disabledReason,
            boolean requiresConfirmation,
            @NonNull LauncherToolRegistry.ToolRisk risk,
            @Nullable JSONObject arguments,
            @Nullable String argumentName,
            @Nullable List<String> argumentChoices
        ) {
            this(toolName, title, subtitle, category, bindings, enabled, disabledReason,
                requiresConfirmation, risk, arguments, argumentName, argumentChoices, null,
                Collections.<String>emptyList());
        }

        public Entry(
            @NonNull String toolName,
            @NonNull String title,
            @NonNull String subtitle,
            @NonNull String category,
            @NonNull List<String> bindings,
            boolean enabled,
            @Nullable String disabledReason,
            boolean requiresConfirmation,
            @NonNull LauncherToolRegistry.ToolRisk risk,
            @Nullable JSONObject arguments,
            @Nullable String argumentName,
            @Nullable List<String> argumentChoices,
            @Nullable String iconKey
        ) {
            this(toolName, title, subtitle, category, bindings, enabled, disabledReason,
                requiresConfirmation, risk, arguments, argumentName, argumentChoices, iconKey,
                Collections.<String>emptyList());
        }

        public Entry(
            @NonNull String toolName,
            @NonNull String title,
            @NonNull String subtitle,
            @NonNull String category,
            @NonNull List<String> bindings,
            boolean enabled,
            @Nullable String disabledReason,
            boolean requiresConfirmation,
            @NonNull LauncherToolRegistry.ToolRisk risk,
            @Nullable JSONObject arguments,
            @Nullable String argumentName,
            @Nullable List<String> argumentChoices,
            @Nullable String iconKey,
            @NonNull List<String> aliases
        ) {
            this.arguments = arguments;
            this.iconKey = iconKey;
            this.toolName = toolName;
            this.title = title;
            this.subtitle = subtitle;
            this.category = category;
            this.bindings = Collections.unmodifiableList(new ArrayList<>(bindings));
            this.enabled = enabled;
            this.disabledReason = disabledReason;
            this.requiresConfirmation = requiresConfirmation;
            this.risk = risk;
            this.argumentName = argumentName;
            this.argumentChoices = argumentChoices == null
                ? null : Collections.unmodifiableList(new ArrayList<>(argumentChoices));
            this.aliases = Collections.unmodifiableList(new ArrayList<>(aliases));
        }

        /** This row with {@code aliases} as its other-language titles; this row when already so. */
        @NonNull
        public Entry withAliases(@NonNull List<String> aliases) {
            if (this.aliases.equals(aliases)) return this;
            return new Entry(toolName, title, subtitle, category, bindings, enabled,
                disabledReason, requiresConfirmation, risk, arguments, argumentName,
                argumentChoices, iconKey, aliases);
        }

        /** True when this action is destructive enough to confirm before running. */
        public boolean isDestructive() {
            return risk == LauncherToolRegistry.ToolRisk.HIGH
                || risk == LauncherToolRegistry.ToolRisk.CRITICAL;
        }

        /** True when ⏎ opens a choice list rather than running the action. */
        public boolean isSubmenu() {
            return argumentName != null && argumentChoices != null && !argumentChoices.isEmpty();
        }

        /** True when ⏎ switches the palette into argument mode. */
        public boolean isArgumentPrompt() {
            return argumentName != null && !isSubmenu();
        }

        /**
         * Right-hand column of the row: the compacted stroke that applies, else the marker
         * for what ⏎ will do with the row.
         */
        @NonNull
        public String shortcutLabel() {
            if (isSubmenu()) return "›";
            if (isArgumentPrompt()) return "args";
            if (!bindings.isEmpty()) return compactStroke(bindings.get(0));
            if (LauncherToolRegistry.CATEGORY_APPS.equals(category)) return "app";
            return "";
        }
    }

    /**
     * Compacts a binding into the ledger's shorthand: {@code ctrl+alt+k} reads {@code C-A-k},
     * matching the emacs-style notation the mock uses in the shortcut column.
     *
     * <p>Shift on a single letter prints as that letter in upper case rather than as its own
     * {@code S-} segment, so {@code ctrl+alt+shift+r} reads {@code C-A-R} — the same shorthand the
     * config file accepts for it, and one segment shorter in a column this narrow. Shift on a named
     * key ({@code C-A-S-left}) has no such spelling and keeps the segment.
     */
    @NonNull
    static String compactStroke(@NonNull String stroke) {
        int condition = stroke.indexOf(" (");
        String bare = condition < 0 ? stroke : stroke.substring(0, condition);
        StringBuilder out = new StringBuilder();
        String[] parts = bare.split("\\+");
        String tail = parts.length == 0 ? "" : parts[parts.length - 1];
        boolean letterTail = tail.length() == 1 && Character.isLetter(tail.charAt(0));
        boolean hasShift = false;
        for (String part : parts) {
            if ("shift".equalsIgnoreCase(part)) hasShift = true;
        }
        boolean shiftedLetter = hasShift && letterTail;
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            String lower = part.toLowerCase(Locale.US);
            if (shiftedLetter && "shift".equals(lower)) continue;
            if (out.length() > 0) out.append('-');
            switch (lower) {
                case "ctrl": out.append('C'); break;
                case "alt": out.append('A'); break;
                case "shift": out.append('S'); break;
                case "meta": out.append('M'); break;
                default:
                    out.append(shiftedLetter && i == parts.length - 1
                        ? tail.toUpperCase(Locale.US) : part);
            }
        }
        return out.toString();
    }

    private CommandPaletteFilter() {
    }

    /**
     * Filters and ranks entries for a query.
     *
     * <p>An empty query returns every entry in the order supplied, so the caller's
     * category grouping survives. A non-empty query returns only matches, best
     * first; ties keep the supplied order, and enabled entries outrank disabled
     * ones at equal score.
     */
    @NonNull
    public static List<Entry> filterAndRank(@NonNull List<Entry> entries, @Nullable String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return Collections.unmodifiableList(new ArrayList<>(entries));
        }

        List<Scored> scored = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            int score = score(entry, normalized);
            if (score > SCORE_NONE) {
                scored.add(new Scored(entry, score, i));
            }
        }

        Collections.sort(scored, new Comparator<Scored>() {
            @Override
            public int compare(Scored a, Scored b) {
                if (a.score != b.score) return b.score - a.score;
                if (a.entry.enabled != b.entry.enabled) return a.entry.enabled ? -1 : 1;
                int lengthDelta = a.entry.title.length() - b.entry.title.length();
                if (lengthDelta != 0) return lengthDelta;
                return a.index - b.index;
            }
        });

        List<Entry> result = new ArrayList<>(scored.size());
        for (Scored s : scored) {
            result.add(s.entry);
        }
        return Collections.unmodifiableList(result);
    }

    static int score(@NonNull Entry entry, @NonNull String query) {
        int titleScore = titleScore(entry.title.toLowerCase(Locale.ROOT), query);
        // The other language's title is searched on the same tiers: typing the word in either
        // supported language finds the row whichever language the interface is drawn in.
        for (String alias : entry.aliases) {
            titleScore = Math.max(titleScore, titleScore(alias.toLowerCase(Locale.ROOT), query));
        }
        // The wrong keyboard layout is the everyday bilingual miss: "зфыеу" typed for "paste"
        // (and the reverse) is scored against the title tiers too, a point behind the same
        // word typed right, so a right-layout match always wins the tie.
        String transposed = transposeLayout(query);
        if (!transposed.equals(query)) {
            int transposedScore = titleScore(entry.title.toLowerCase(Locale.ROOT), transposed);
            for (String alias : entry.aliases) {
                transposedScore = Math.max(transposedScore,
                    titleScore(alias.toLowerCase(Locale.ROOT), transposed));
            }
            if (transposedScore > SCORE_NONE) titleScore = Math.max(titleScore, transposedScore - 1);
        }
        if (titleScore > SCORE_NONE) return titleScore;

        // "split pane" should find pane.split_vertical, so match the id with its
        // separators treated as spaces.
        String id = entry.toolName.toLowerCase(Locale.ROOT).replace('.', ' ').replace('_', ' ');
        if (id.contains(query)) return SCORE_ID_SUBSTRING;

        String category = entry.category.toLowerCase(Locale.ROOT);
        if (category.startsWith(query) || category.contains(query)) return SCORE_CATEGORY_MATCH;

        // Bindings are searchable so "ctrl+alt+v" finds its action.
        for (String binding : entry.bindings) {
            if (binding.toLowerCase(Locale.ROOT).contains(query)) return SCORE_TEXT_MATCH;
        }
        // Descriptions are deliberately NOT searched. They are prose, so any common word matches
        // several unrelated rows — "what" pulled in Key inspector, whose description happens to
        // contain it, alongside the WhatsApp row the user was after. A row has to earn its place
        // by what it says, what it is called, or what it is bound to.
        return SCORE_NONE;
    }

    /** The title tiers for one already-lowercased title (or alias) against a lowercased query. */
    static int titleScore(@NonNull String lowerTitle, @NonNull String query) {
        if (lowerTitle.equals(query)) return SCORE_EXACT_TITLE;
        if (lowerTitle.startsWith(query)) return SCORE_TITLE_PREFIX;

        for (String word : lowerTitle.split("[\\s/\\-]+")) {
            if (!word.isEmpty() && word.startsWith(query)) return SCORE_WORD_PREFIX;
        }
        if (lowerTitle.contains(query)) return SCORE_TITLE_SUBSTRING;
        if (query.length() >= FUZZY_MIN_QUERY_LENGTH && isSubsequence(query, lowerTitle)) {
            return SCORE_TITLE_SUBSEQUENCE;
        }
        return SCORE_NONE;
    }

    /**
     * {@code query} retyped as if the other keyboard layout (EN ⇄ RU, ЙЦУКЕН) were active.
     * Letters outside the two rows — and every non-letter — pass through unchanged, so bindings
     * and numbers are never transposed into noise. Pure, so the mapping tests on the JVM.
     */
    @NonNull
    static String transposeLayout(@NonNull String query) {
        StringBuilder out = new StringBuilder(query.length());
        for (int i = 0; i < query.length(); i++) {
            char c = query.charAt(i);
            char mapped = transposeChar(c);
            out.append(mapped);
        }
        return out.toString();
    }

    private static char transposeChar(char c) {
        switch (c) {
            case 'q': return 'й'; case 'w': return 'ц'; case 'e': return 'у';
            case 'r': return 'к'; case 't': return 'е'; case 'y': return 'н';
            case 'u': return 'г'; case 'i': return 'ш'; case 'o': return 'щ';
            case 'p': return 'з'; case 'a': return 'ф'; case 's': return 'ы';
            case 'd': return 'в'; case 'f': return 'а'; case 'g': return 'п';
            case 'h': return 'р'; case 'j': return 'о'; case 'k': return 'л';
            case 'l': return 'д'; case 'z': return 'я'; case 'x': return 'ч';
            case 'c': return 'с'; case 'v': return 'м'; case 'b': return 'и';
            case 'n': return 'т'; case 'm': return 'ь';
            case 'й': return 'q'; case 'ц': return 'w'; case 'у': return 'e';
            case 'к': return 'r'; case 'е': return 't'; case 'н': return 'y';
            case 'г': return 'u'; case 'ш': return 'i'; case 'щ': return 'o';
            case 'з': return 'p'; case 'х': return '['; case 'ъ': return ']';
            case 'ф': return 'a'; case 'ы': return 's'; case 'в': return 'd';
            case 'а': return 'f'; case 'п': return 'g'; case 'р': return 'h';
            case 'о': return 'j'; case 'л': return 'k'; case 'д': return 'l';
            case 'ж': return ';'; case 'э': return '\''; case 'я': return 'z';
            case 'ч': return 'x'; case 'с': return 'c'; case 'м': return 'v';
            case 'и': return 'b'; case 'т': return 'n'; case 'ь': return 'm';
            case 'б': return ','; case 'ю': return '.';
            default: return c;
        }
    }

    /** True when every character of {@code query} appears in order within {@code candidate}. */
    static boolean isSubsequence(@NonNull String query, @NonNull String candidate) {
        int q = 0;
        for (int c = 0; c < candidate.length() && q < query.length(); c++) {
            if (candidate.charAt(c) == query.charAt(q)) q++;
        }
        return q == query.length();
    }

    private static final class Scored {
        final Entry entry;
        final int score;
        final int index;

        Scored(Entry entry, int score, int index) {
            this.entry = entry;
            this.score = score;
            this.index = index;
        }
    }
}
