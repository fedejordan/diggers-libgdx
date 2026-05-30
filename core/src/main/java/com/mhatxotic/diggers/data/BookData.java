package com.mhatxotic.diggers.data;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

/**
 * Book of Zarg page data. Port of book-en/fr/de/it.lua.
 *
 * Each Page has:
 *   text         — word-wrapped body text (supports \n for explicit breaks)
 *   illustration — optional sprite tile from bookpage.png: {tileId, x, y}, or null
 *   lineSpacing  — optional custom line spacing (0 = use default)
 *   hotspots     — optional in-page click links: each int[5] = {x,y,w,h,gotoPage}
 *
 * Text content is loaded from `book/<lang>.txt` resource files.
 * Structural metadata (illustrations, hotspot coordinates) is embedded here.
 *
 * Language codes: "en", "fr", "de", "it"
 */
public final class BookData {

    private BookData() {}

    /** Supported language codes in display order (EN, FR, DE, IT). */
    public static final String[] LANGUAGES = { "en", "fr", "de", "it" };

    /** Sprite tile index within bookpage.png for flag icons 0-3 (EN,FR,DE,IT). */
    public static final int[] FLAG_SPRITE_OFFSET = { 31, 32, 33, 34 };

    /** One page of the Book of Zarg. */
    public static final class Page {
        /** Body text. Supports \n for line breaks. */
        public final String text;
        /** Optional sprite overlay from bookpage.png: {tileId, x, y}, or null. */
        public final int[]  illustration;
        /** Custom line spacing in pixels, 0 = default. */
        public final float  lineSpacing;
        /** In-page hotspots: each int[5] = {x, y, w, h, gotoPage}. May be empty. */
        public final int[][] hotspots;

        public Page(String text, int[] illustration, float lineSpacing, int[][] hotspots) {
            this.text         = text;
            this.illustration = illustration;
            this.lineSpacing  = lineSpacing;
            this.hotspots     = hotspots != null ? hotspots : new int[0][];
        }

        public Page(String text) {
            this(text, null, 0f, null);
        }
    }

    // -----------------------------------------------------------------------
    // Structural metadata: illustrations and in-page hotspot coordinates.
    // Pages are 1-based; index 0 is null.
    // -----------------------------------------------------------------------

    /**
     * Per-language destination pages for the 11 chapter-index hotspots on
     * page 2. Layout (x/y/w/h) is the same across languages; only the goto
     * page number varies because each translation has a different page count.
     * Source: H={...} table in book-{lang}.lua.
     */
    private static final int[] CHAPTER_PAGES_EN = { 3, 8, 20, 23, 31, 36, 53, 55, 68, 72, 74 };
    private static final int[] CHAPTER_PAGES_FR = { 3, 8, 19, 22, 34, 39, 60, 62, 76, 80, 82 };
    private static final int[] CHAPTER_PAGES_DE = { 3, 8, 17, 20, 34, 38, 56, 58, 72, 76, 79 };
    private static final int[] CHAPTER_PAGES_IT = { 3, 8, 19, 22, 34, 39, 57, 59, 72, 76, 78 };

    /** Y rows for the 11 chapter index hotspots (same for all languages). */
    private static final int[] CHAPTER_ROW_Y = { 51, 62, 73, 84, 95, 106, 117, 128, 139, 150, 161 };

    /** Public for keyboard shortcuts in BookScreen — returns 11 page indices. */
    public static int[] chapterPagesFor(String lang) {
        if (lang == null) return CHAPTER_PAGES_EN;
        switch (lang.toLowerCase()) {
            case "fr": return CHAPTER_PAGES_FR;
            case "de": return CHAPTER_PAGES_DE;
            case "it": return CHAPTER_PAGES_IT;
            default:   return CHAPTER_PAGES_EN;
        }
    }

    /** Build the page-2 hotspot rows for the given language. */
    private static int[][] buildPage2Hotspots(String lang) {
        int[] gotos = chapterPagesFor(lang);
        int[][] rows = new int[gotos.length][];
        for (int i = 0; i < gotos.length; i++) {
            rows[i] = new int[]{ 77, CHAPTER_ROW_Y[i], 224, 7, gotos[i] };
        }
        return rows;
    }

    /** Hotspot links on page 2 (Chapter Headings index) — English default. */
    private static final int[][] PAGE2_HOTSPOTS = buildPage2Hotspots("en");

    /**
     * Illustration metadata per page. Indexed by 1-based page number.
     * {tileId, x, y} into bookpage.png, or null if no illustration.
     *
     * Indexed by EN page numbers only — {@link #getPages(String)} discards
     * the illustration entry for any non-EN language (the chapter content
     * lives at different page indices in FR/DE/IT, so applying the EN art
     * would put it on the wrong pages). Per-language illustration tables
     * are intentionally not ported.
     */
    private static final int[][] ILLUSTRATIONS = new int[82][];  // [0..81], 1-based
    /** Line-spacing override per page (0 = default). Indexed 1-based. */
    private static final float[] LINE_SPACINGS  = new float[82];

    static {
        // Illustrations: page → {tileId, x, y} from book-en.lua I fields
        // Page numbers verified by agent against sequential page order in source.
        ILLUSTRATIONS[14] = new int[]{ 1, 164, 54 };
        ILLUSTRATIONS[15] = new int[]{ 2, 164, 24 };
        ILLUSTRATIONS[16] = new int[]{ 3, 164, 24 };
        ILLUSTRATIONS[17] = new int[]{ 4,  96, 51 };
        ILLUSTRATIONS[18] = new int[]{ 5, 140, 44 };
        ILLUSTRATIONS[23] = new int[]{ 6, 210, 41 };
        ILLUSTRATIONS[25] = new int[]{ 7, 200, 15 };
        ILLUSTRATIONS[27] = new int[]{ 8, 210, 20 };
        ILLUSTRATIONS[29] = new int[]{ 9, 210, 20 };
        ILLUSTRATIONS[37] = new int[]{10, 200, 15 };
        ILLUSTRATIONS[38] = new int[]{11, 200, 15 };
        ILLUSTRATIONS[39] = new int[]{12,  96, 15 };
        ILLUSTRATIONS[42] = new int[]{13,  96, 15 };
        ILLUSTRATIONS[44] = new int[]{14,  96, 15 };
        ILLUSTRATIONS[46] = new int[]{15,  96, 15 };
        ILLUSTRATIONS[48] = new int[]{16,  96, 15 };
        ILLUSTRATIONS[55] = new int[]{17, 196, 29 };
        ILLUSTRATIONS[56] = new int[]{18, 196, 29 };
        ILLUSTRATIONS[57] = new int[]{19, 196, 29 };
        ILLUSTRATIONS[58] = new int[]{20, 196, 29 };
        ILLUSTRATIONS[59] = new int[]{21, 196, 29 };
        ILLUSTRATIONS[60] = new int[]{22, 196, 29 };
        ILLUSTRATIONS[61] = new int[]{23, 196, 29 };
        ILLUSTRATIONS[62] = new int[]{24, 196, 29 };
        ILLUSTRATIONS[63] = new int[]{25, 196, 29 };
        ILLUSTRATIONS[64] = new int[]{26, 196, 29 };
        ILLUSTRATIONS[65] = new int[]{27, 196, 29 };
        ILLUSTRATIONS[66] = new int[]{28, 196, 29 };
        ILLUSTRATIONS[67] = new int[]{29, 196, 29 };
        ILLUSTRATIONS[77] = new int[]{30, 212, 74 };

        // Line spacing overrides (negative = tighter, from book-en.lua L fields)
        LINE_SPACINGS[14] = -1.5f;
        LINE_SPACINGS[15] = -1.5f;
        LINE_SPACINGS[16] = -0.75f;
        LINE_SPACINGS[17] = -0.75f;
        LINE_SPACINGS[18] = -1.5f;
    }

    /**
     * Load pages for the given language code from `book/<lang>.txt`.
     * Returns a 1-based array (index 0 is null). Falls back to English.
     */
    public static Page[] getPages(String lang) {
        String path = "book/" + lang.toLowerCase() + ".txt";
        FileHandle fh = Gdx.files.internal(path);
        if (!fh.exists()) {
            if (!"en".equalsIgnoreCase(lang)) {
                Gdx.app.log("BookData", "No book for lang=" + lang + ", falling back to EN");
                return getPages("en");
            }
            Gdx.app.error("BookData", "Missing book/en.txt — using stub");
            return stubPages();
        }
        return parsePages(fh.readString("UTF-8"), lang);
    }

    /** Parse the book text file. Format: =PAGE N=\ntext...\n\n=PAGE N+1=\n... */
    private static Page[] parsePages(String content, String lang) {
        String[] sections = content.split("=PAGE \\d+=\\n?");
        // sections[0] is content before first =PAGE 1= marker (usually empty)
        // sections[1] is page 1 text, sections[2] is page 2, etc.
        int pageCount = sections.length - 1;
        if (pageCount <= 0) {
            Gdx.app.error("BookData", "book/" + lang + ".txt has no pages");
            return stubPages();
        }
        // Resolve per-language chapter destinations once per parse.
        int[][] page2Hotspots = buildPage2Hotspots(lang);
        boolean isEnglish = lang == null || "en".equalsIgnoreCase(lang);
        Page[] pages = new Page[pageCount + 1]; // 1-based
        for (int i = 1; i <= pageCount; i++) {
            // Hand-rolled trailing-whitespace strip — String.stripTrailing()
            // is Java 11+, and MobiVM's iOS runtime only ships Java 8 APIs.
            // Calling it crashes the Help screen on first parse.
            String text = sections[i];
            int end = text.length();
            while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) end--;
            text = text.substring(0, end);
            // Illustrations and line spacings are keyed by EN page numbers;
            // applying them to other languages would put art on the wrong pages.
            int[]  ill  = (isEnglish && i < ILLUSTRATIONS.length) ? ILLUSTRATIONS[i] : null;
            float  ls   = (isEnglish && i < LINE_SPACINGS.length) ? LINE_SPACINGS[i] : 0f;
            int[][] hs  = (i == 2) ? page2Hotspots : null;
            pages[i] = new Page(text, ill, ls, hs);
        }
        return pages;
    }

    /** Minimal stub when resource file is missing. */
    private static Page[] stubPages() {
        return new Page[]{
            null,
            new Page("THE BOOK OF ZARG\n\nBook content not available."),
            new Page("CHAPTER HEADINGS", null, 0f, PAGE2_HOTSPOTS),
        };
    }

    /** Total page count (English). */
    public static final int PAGE_COUNT = 81;
}
