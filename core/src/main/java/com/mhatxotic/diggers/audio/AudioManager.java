package com.mhatxotic.diggers.audio;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import java.util.HashMap;
import java.util.Map;
import com.mhatxotic.diggers.DiggerGame;

/**
 * Music and sound effect manager. Port of audio.lua.
 *
 * Music: one track at a time, looping, with volume control.
 * Sounds: fire-and-forget or looping, keyed by asset path.
 *
 * Volume model:
 *   • {@code userMusicVolume} — the player's preference (SetupScreen / cvar);
 *     applied when a new track starts and never touched by {@code FadeSystem}.
 *   • {@code currentMusic.getVolume()} — the libGDX-side instantaneous volume,
 *     which FadeSystem multiplies by {@code userMusicVolume} during transitions.
 */
public class AudioManager {

    private final DiggerGame game;

    private Music currentMusic;
    /** User's persistent music-volume preference (0..1). */
    private float userMusicVolume = 1.0f;
    private float sfxVolume       = 1.0f;

    // Active looping sounds: path → (Sound, instanceId)
    private final Map<String, long[]> loopingSounds = new HashMap<>();

    public AudioManager(DiggerGame game) {
        this.game = game;
    }

    // -------------------------------------------------------------------------
    // Music (PlayMusic / StopMusic / MusicVolume)
    // -------------------------------------------------------------------------

    /**
     * Play a music track at the user's preferred volume. If the same Music
     * instance is already playing, the call is a no-op (avoids stop+restart
     * that would cut the track between screens that share a soundtrack).
     */
    public void playMusic(Music music, boolean loop) {
        if (music == null) return;
        if (music == currentMusic && music.isPlaying()) {
            music.setLooping(loop);
            music.setVolume(userMusicVolume);
            return;
        }
        stopMusic();
        currentMusic = music;
        currentMusic.setLooping(loop);
        currentMusic.setVolume(userMusicVolume);
        currentMusic.play();
    }

    public void playMusic(Music music) { playMusic(music, true); }

    public void stopMusic() {
        if (currentMusic != null) {
            currentMusic.stop();
            currentMusic = null;
        }
    }

    /**
     * Update the user's music-volume preference. Applied immediately to the
     * currently playing track (if any).
     */
    public void setMusicVolume(float volume) {
        userMusicVolume = Math.max(0f, Math.min(1f, volume));
        if (currentMusic != null) currentMusic.setVolume(userMusicVolume);
    }

    /**
     * Set the instantaneous playback volume without affecting the saved user
     * preference. Used by {@link com.mhatxotic.diggers.render.FadeSystem} to
     * animate music in/out around the user's volume.
     */
    public void setPlaybackMusicVolume(float volume) {
        if (currentMusic != null) {
            currentMusic.setVolume(Math.max(0f, Math.min(1f, volume)));
        }
    }

    /** Get current playback position in seconds. Equivalent to GetMusic() in audio.lua. */
    public float getMusicPosition() {
        return currentMusic != null ? currentMusic.getPosition() : 0f;
    }

    public boolean isMusicPlaying() {
        return currentMusic != null && currentMusic.isPlaying();
    }

    // -------------------------------------------------------------------------
    // Sound effects (PlaySound / PlaySoundAtObject / LoopSound / StopLoopSound)
    // -------------------------------------------------------------------------

    /** Play a one-shot sound effect. */
    public void playSound(Sound sound) {
        if (sound != null) sound.play(sfxVolume);
    }

    /** Play a sound with panning based on horizontal position (0–320). */
    public void playSoundAt(Sound sound, float worldX) {
        if (sound == null) return;
        // Pan: -1 (left) to +1 (right), centred at x=160
        float pan = (worldX - 160f) / 160f;
        pan = Math.max(-1f, Math.min(1f, pan));
        sound.play(sfxVolume, 1f, pan);
    }

    /** Start looping a sound. Key is used to stop it later. */
    public void loopSound(String key, Sound sound) {
        if (sound == null || loopingSounds.containsKey(key)) return;
        long id = sound.loop(sfxVolume);
        loopingSounds.put(key, new long[]{ id, System.identityHashCode(sound) });
    }

    /** Stop a looping sound by key. */
    public void stopLoopSound(String key, Sound sound) {
        long[] entry = loopingSounds.remove(key);
        if (entry != null && sound != null) sound.stop(entry[0]);
    }

    // -------------------------------------------------------------------------
    // Volume control
    // -------------------------------------------------------------------------

    public void setSfxVolume(float volume) {
        sfxVolume = Math.max(0f, Math.min(1f, volume));
    }

    public float getMusicVolume() { return userMusicVolume; }
    public float getSfxVolume()   { return sfxVolume; }

    public void dispose() {
        stopMusic();
        loopingSounds.clear();
    }
}
