package com.mhatxotic.diggers.asset;

import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Texture;

/** Paths and descriptors for all game assets. Derived from asset.lua. */
public final class AssetDescriptors {

    private AssetDescriptors() {}

    // Textures
    public static final AssetDescriptor<Texture> SPRITES    = tex("tex/sprites.png");
    public static final AssetDescriptor<Texture> FONT16     = tex("tex/font16.png");
    public static final AssetDescriptor<Texture> FONT8      = tex("tex/font8.png");
    public static final AssetDescriptor<Texture> FONT5      = tex("tex/font5.png");
    public static final AssetDescriptor<Texture> FONT10     = tex("tex/font10.png");
    public static final AssetDescriptor<Texture> SMASK      = tex("tex/smask.png");
    public static final AssetDescriptor<Texture> LMASK      = tex("tex/lmask.png");
    public static final AssetDescriptor<Texture> TITLE      = tex("tex/title.png");
    public static final AssetDescriptor<Texture> LOBBY_C    = tex("tex/lobbyc.png");
    public static final AssetDescriptor<Texture> LOBBY_O    = tex("tex/lobbyo.png");
    public static final AssetDescriptor<Texture> MAP        = tex("tex/map.png");
    public static final AssetDescriptor<Texture> TNT_MAP    = tex("tex/tntmap.png");
    public static final AssetDescriptor<Texture> RACE       = tex("tex/race.png");
    public static final AssetDescriptor<Texture> SHOP       = tex("tex/shop.png");
    public static final AssetDescriptor<Texture> BANK       = tex("tex/bank.png");
    public static final AssetDescriptor<Texture> FILE       = tex("tex/file.png");
    public static final AssetDescriptor<Texture> SCENE      = tex("tex/scene.png");
    public static final AssetDescriptor<Texture> CNTRL      = tex("tex/cntrl.png");
    public static final AssetDescriptor<Texture> END        = tex("tex/end.png");
    public static final AssetDescriptor<Texture> END_RACE1  = tex("tex/endrace1.png");
    public static final AssetDescriptor<Texture> END_RACE2  = tex("tex/endrace2.png");
    public static final AssetDescriptor<Texture> END_RACE3  = tex("tex/endrace3.png");
    public static final AssetDescriptor<Texture> END_RACE4  = tex("tex/endrace4.png");
    public static final AssetDescriptor<Texture> BOOK_COVER = tex("tex/bookcover.png");
    public static final AssetDescriptor<Texture> BOOK_PAGE  = tex("tex/bookpage.png");
    public static final AssetDescriptor<Texture> VIGNETTE   = tex("tex/vignette.png");
    public static final AssetDescriptor<Texture> ZMTC       = tex("tex/zmtc.png");
    // Terrain sheets
    public static final AssetDescriptor<Texture> DESERT     = tex("tex/desert.png");
    public static final AssetDescriptor<Texture> GRASS      = tex("tex/grass.png");
    public static final AssetDescriptor<Texture> ISLANDS    = tex("tex/islands.png");
    public static final AssetDescriptor<Texture> JUNGLE     = tex("tex/jungle.png");
    public static final AssetDescriptor<Texture> MOUNTAIN   = tex("tex/mountain.png");
    public static final AssetDescriptor<Texture> ROCK       = tex("tex/rock.png");
    public static final AssetDescriptor<Texture> SNOW       = tex("tex/snow.png");

    // Music
    public static final AssetDescriptor<Music> MUS_TITLE   = mus("mus/title.ogg");
    public static final AssetDescriptor<Music> MUS_LOBBY   = mus("mus/lobby.ogg");
    public static final AssetDescriptor<Music> MUS_GAME    = mus("mus/game.ogg");
    public static final AssetDescriptor<Music> MUS_BANK    = mus("mus/bank.ogg");
    public static final AssetDescriptor<Music> MUS_SHOP    = mus("mus/shop.ogg");
    public static final AssetDescriptor<Music> MUS_SCORE   = mus("mus/score.ogg");
    public static final AssetDescriptor<Music> MUS_WIN     = mus("mus/win.ogg");
    public static final AssetDescriptor<Music> MUS_LOSE    = mus("mus/lose.ogg");
    public static final AssetDescriptor<Music> MUS_SELECT  = mus("mus/select.ogg");
    public static final AssetDescriptor<Music> MUS_CREDITS = mus("mus/credits.ogg");
    public static final AssetDescriptor<Music> MUS_SETUP   = mus("mus/setup.ogg");

    // Sound effects
    public static final AssetDescriptor<Sound> SFX_CLICK    = sfx("sfx/click.ogg");
    public static final AssetDescriptor<Sound> SFX_SELECT   = sfx("sfx/select.ogg");
    public static final AssetDescriptor<Sound> SFX_DIG      = sfx("sfx/dig.ogg");
    public static final AssetDescriptor<Sound> SFX_GEM      = sfx("sfx/gem.ogg");
    public static final AssetDescriptor<Sound> SFX_SALE     = sfx("sfx/sale.ogg");
    public static final AssetDescriptor<Sound> SFX_TELEPORT = sfx("sfx/teleport.ogg");
    public static final AssetDescriptor<Sound> SFX_TNT      = sfx("sfx/tnt.ogg");
    public static final AssetDescriptor<Sound> SFX_JUMP     = sfx("sfx/jump.ogg");
    public static final AssetDescriptor<Sound> SFX_PUNCH    = sfx("sfx/punch.ogg");
    public static final AssetDescriptor<Sound> SFX_KICK     = sfx("sfx/kick.ogg");
    public static final AssetDescriptor<Sound> SFX_SWITCH   = sfx("sfx/switch.ogg");
    public static final AssetDescriptor<Sound> SFX_GOPEN    = sfx("sfx/gopen.ogg");
    public static final AssetDescriptor<Sound> SFX_GCLOSE   = sfx("sfx/gclose.ogg");
    public static final AssetDescriptor<Sound> SFX_ALERT    = sfx("sfx/alert.ogg");
    public static final AssetDescriptor<Sound> SFX_HOLO     = sfx("sfx/holo.ogg");
    public static final AssetDescriptor<Sound> SFX_HOLOLOOP = sfx("sfx/hololoop.ogg");
    public static final AssetDescriptor<Sound> SFX_DIG_H    = sfx("sfx/dhabbish.ogg");
    public static final AssetDescriptor<Sound> SFX_DIG_G    = sfx("sfx/dgrablin.ogg");
    public static final AssetDescriptor<Sound> SFX_DIG_Q    = sfx("sfx/dquarior.ogg");
    public static final AssetDescriptor<Sound> SFX_DIG_F    = sfx("sfx/dftarg.ogg");

    private static AssetDescriptor<Texture> tex(String path) {
        return new AssetDescriptor<>(path, Texture.class);
    }

    private static AssetDescriptor<Music> mus(String path) {
        return new AssetDescriptor<>(audioPath(path), Music.class);
    }

    private static AssetDescriptor<Sound> sfx(String path) {
        return new AssetDescriptor<>(audioPath(path), Sound.class);
    }

    /** iOS's AVAudioPlayer + ObjectAL can't decode Ogg Vorbis (OSStatus
     *  'typ?' = kAudioFileUnsupportedFileTypeError). The asset pipeline
     *  ships parallel .m4a (AAC) versions of every .ogg in mus/ and sfx/;
     *  on iOS we rewrite the path to point at the .m4a so the audio
     *  actually plays. Desktop + Android keep using .ogg (smaller files,
     *  no quality re-encode hit). */
    private static String audioPath(String path) {
        if (path.endsWith(".ogg")
            && com.badlogic.gdx.Gdx.app != null
            && com.badlogic.gdx.Gdx.app.getType()
                == com.badlogic.gdx.Application.ApplicationType.iOS) {
            return path.substring(0, path.length() - 4) + ".m4a";
        }
        return path;
    }
}
