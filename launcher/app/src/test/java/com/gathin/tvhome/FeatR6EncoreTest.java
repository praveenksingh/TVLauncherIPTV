package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Round 6 on Encore: what Play says for a title begun on IPTV, and the other pure logic of this round. */
public class FeatR6EncoreTest {

    @Test
    public void resumeWordsForAFilmSayWhatIsLeft() {
        assertEquals("Resume on IPTV   ·   1h 12m left", Today.resumeWords("", 600_000, 600_000 + 72 * 60_000));
    }

    @Test
    public void resumeWordsForAnEpisodeNameIt() {
        assertEquals("Resume on IPTV   ·   S1 E3   ·   12m left", Today.resumeWords("S1 E3 · Pilot", 60_000, 13 * 60_000));
    }

    @Test
    public void resumeWordsForUpNextNameTheNextEpisode() {
        assertEquals("Next on IPTV   ·   S2 E4", Today.resumeWords("S2E4", IptvStore.UP_NEXT, 1));
        assertEquals("Next episode on IPTV", Today.resumeWords(null, IptvStore.UP_NEXT, 1));
    }
}
