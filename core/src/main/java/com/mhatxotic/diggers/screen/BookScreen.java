package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.BookData;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * In-game manual (Book of Zarg). Port of book.lua.
 *
 * State machine:
 *   LOADING   — assets loading
 *   FADING_IN — fade-in animation
 *   COVER     — showing bookcover.png; ENTER/click to open, ESC to exit
 *   READING   — showing bookpage.png with text; LEFT/RIGHT to navigate, ESC to exit
 *   FADING_OUT — fade-out animation
 *
 * Page rendering:
 *   Background: zmtc.png at (-54, 0)
 *   Shadow:     RenderShadow (8, 8, 312, 208)
 *   Cover:      bookcover.png at (8, 8)
 *   Page:       bookpage.png at (8, 8), then word-wrapped text at (28, 28, maxW=270)
 *   Flags:      sprites 31-34 at y=216, x=8+(i*24) for EN/FR/DE/IT
 *   Illustration: blitSLT(bookpage, tileId, x, y) if page has one
 *
 * Navigation from CntrlScreen; returns to CntrlScreen on exit.
 */
public class BookScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, COVER, READING, FADING_OUT }

    private State   state = State.LOADING;
    private Texture texCover;
    private Texture texPage;
    private Texture texZmtc;
    private Texture texSprites;

    // Book state
    private BookData.Page[] pages;
    private int    currentPage = 1;
    private String lang        = "en";

    // Text area within page graphic. Port of book.lua L54:
    // PrintW(fontSpeech, 77, 28, 298, strText) — Lua's PrintW takes an
    // ABSOLUTE wrap-X (right edge), so widthDelta = 298 - 77 = 221. The
    // book.png left margin contains a decorative book binding from x=8..76;
    // text must start at x=77 to clear it.
    private static final float TEXT_X     = 77f;
    private static final float TEXT_Y     = 28f;
    private static final float TEXT_MAX_W = 221f;

    // Flag hotspot y position from book.lua
    private static final float FLAG_Y = 216f;

    public BookScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[] {
                AssetDescriptors.BOOK_COVER,
                AssetDescriptors.BOOK_PAGE,
                AssetDescriptors.ZMTC,
                AssetDescriptors.SPRITES,
            },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texCover   = game.assetLoader.get(AssetDescriptors.BOOK_COVER);
        texPage    = game.assetLoader.get(AssetDescriptors.BOOK_PAGE);
        texZmtc    = game.assetLoader.get(AssetDescriptors.ZMTC);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);

        // Load persisted language preference (empty → auto-detect → English).
        String saved = game.cvarSystem.getString(
            com.mhatxotic.diggers.engine.CvarSystem.GAM_LANG, "");
        if (saved.isEmpty()) saved = java.util.Locale.getDefault().getLanguage();
        loadLanguage(saved);

        game.fade.start(1.0f, 0.0f, 0.04f, this::renderCover, () -> {
            state = State.COVER;
            registerCoverHotspots();
        });
        state = State.FADING_IN;
    }

    private void loadLanguage(String newLang) {
        lang  = newLang;
        pages = BookData.getPages(lang);
        currentPage = 1;
        // Persist the active language so the choice survives between sessions.
        game.cvarSystem.setString(
            com.mhatxotic.diggers.engine.CvarSystem.GAM_LANG, lang);
    }

    // -------------------------------------------------------------------------
    // Hotspot registration
    // -------------------------------------------------------------------------

    private void registerCoverHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // exit strip (full screen, lower priority — added first). Disabled on
        // touch so a stray finger on the cover doesn't kick the user out —
        // the explicit BACK chip in the letterbox handles that.
        if (!touch) {
            hm.add(2, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> goExit());
        }
        // open-book area (inner page)
        hm.add(1, 8, 8, 304, 200, btn -> openBook());
        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goExit);
            game.menuLetterbox.addButton("OPEN", this::openBook);
            game.menuLetterbox.setActive(true);
        }
    }

    private void registerPageHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // exit strip (lowest priority). Same touch-suppression rationale as
        // registerCoverHotspots — letterbox BACK handles exit explicitly.
        if (!touch) {
            hm.add(10, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> goExit());
        }
        // language flags at bottom-left: EN FR DE IT (16×16 each)
        for (int i = 0; i < BookData.LANGUAGES.length; i++) {
            final String langCode = BookData.LANGUAGES[i];
            int fx = 8 + i * 24;
            hm.add(9 - i, fx, (int)FLAG_Y, fx + 16, (int)FLAG_Y + 16,
                btn -> selectLanguage(langCode));
        }
        // Navigation: left third = prev, right third = next
        hm.add(3, 8,   8, 108, 208, btn -> goPage(currentPage - 1));
        hm.add(4, 212, 8, 312, 208, btn -> goPage(currentPage + 1));
        // in-page hotspots (chapter jumps from page 2).
        // PAGE2_HOTSPOTS stores Lua (x, y, w, h, gotoPage) — convert to (x1,y1,x2,y2).
        if (pages != null && currentPage >= 1 && currentPage < pages.length) {
            BookData.Page p = pages[currentPage];
            if (p != null && p.hotspots != null) {
                for (int[] hs : p.hotspots) {
                    final int dest = hs[4];
                    hm.add(5, hs[0], hs[1], hs[0] + hs[2], hs[1] + hs[3],
                        btn -> goPage(dest));
                }
            }
        }
        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goExit);
            game.menuLetterbox.addButton("▶ NEXT", () -> goPage(currentPage + 1));
            game.menuLetterbox.addButton("◀ PREV", () -> goPage(currentPage - 1));
            game.menuLetterbox.setActive(true);
        }
    }

    // -------------------------------------------------------------------------
    // Logic
    // -------------------------------------------------------------------------

    @Override
    protected void logic(float delta) {
        switch (state) {
            case COVER:
                if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) goExit();
                if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER))  openBook();
                break;
            case READING:
                if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) goExit();
                if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT))   goPage(currentPage - 1);
                if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT))  goPage(currentPage + 1);
                // Number-key shortcuts derive their destinations from the active
                // language's chapter table (11 entries: chapters 1..11).
                int[] chapters = BookData.chapterPagesFor(lang);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1))  goPage(chapters[0]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2))  goPage(chapters[1]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3))  goPage(chapters[2]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_4))  goPage(chapters[3]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_5))  goPage(chapters[4]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_6))  goPage(chapters[5]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_7))  goPage(chapters[6]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_8))  goPage(chapters[7]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_9))  goPage(chapters[8]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_0))  goPage(chapters[9]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.MINUS))  goPage(chapters[10]);
                if (Gdx.input.isKeyJustPressed(Input.Keys.BACKSPACE)) goPage(2);
                break;
            default:
                break;
        }
    }

    // -------------------------------------------------------------------------
    // Rendering
    // -------------------------------------------------------------------------

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
            return;
        }
        switch (state) {
            case COVER:   renderCover(); break;
            case READING: renderPage();  break;
            default:      break;
        }
    }

    private void renderBackground() {
        game.blit.blitLT(texZmtc, -54, 0);
        game.blit.renderShadow(texSprites, 8, 8, 312, 208);
    }

    private void renderCover() {
        renderBackground();
        game.blit.blitLT(texCover, 8, 8);
    }

    private void renderPage() {
        renderBackground();
        game.blit.blitLT(texPage, 8, 8);

        // Render page text. Use fontTiny (scale 0.6) so the wrapped body fits in
        // the 221×~170 px text area on the page texture. fontLittle (0.8) was
        // tried in R68 for readability but overflows vertically on dense pages
        // (page 1 paragraph wraps to ~18 lines, exceeding the canvas).
        // Sepia tint mimics the book ink colour (Lua: 0.45, 0.3, 0.22).
        BookData.Page page = (pages != null && currentPage < pages.length) ? pages[currentPage] : null;
        if (page != null && page.text != null) {
            game.blit.setFontColor(game.blit.fontTiny, 0.45f, 0.3f, 0.22f, 1f);
            game.blit.printW(game.blit.fontTiny, TEXT_X, TEXT_Y, TEXT_MAX_W, page.text);
            game.blit.resetFontColor(game.blit.fontTiny);
        }

        // Render illustration if this page has one
        if (page != null && page.illustration != null) {
            int[] ill = page.illustration;
            game.blit.blitSLT(texPage, ill[0], ill[1], ill[2]);
        }

        // Render language flag buttons (sprites 31-34) with shadow
        for (int i = 0; i < 4; i++) {
            float fx = 8 + i * 24f;
            game.blit.blitSLT(texPage, BookData.FLAG_SPRITE_OFFSET[i], fx, FLAG_Y);
            game.blit.renderShadow(texSprites, fx, FLAG_Y, fx + 16, FLAG_Y + 16);
        }
    }

    // -------------------------------------------------------------------------
    // Actions
    // -------------------------------------------------------------------------

    private void openBook() {
        if (state != State.COVER) return;
        currentPage = 1;
        state = State.READING;
        registerPageHotspots();
    }

    private void goPage(int dest) {
        if (state != State.READING) return;
        int maxPage = (pages != null) ? pages.length - 1 : BookData.PAGE_COUNT;
        currentPage = Math.max(1, Math.min(dest, maxPage));
        registerPageHotspots();
    }

    private void selectLanguage(String newLang) {
        if (state != State.READING) return;
        int savedPage = currentPage;
        loadLanguage(newLang);
        currentPage = Math.max(1, Math.min(savedPage, pages.length - 1));
        registerPageHotspots();
    }

    private void goExit() {
        if (state == State.FADING_OUT) return;
        final boolean wasReading = (state == State.READING);
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f,
            wasReading ? this::renderPage : this::renderCover,
            () -> game.screenManager.replace(new CntrlScreen(game)),
            true);
    }

    @Override
    public void dispose() {}
}
