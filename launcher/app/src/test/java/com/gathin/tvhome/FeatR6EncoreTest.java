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

    private static String[] t(String id) {
        return new String[]{"Name " + id, "2020", "", id, "US"};
    }

    @Test
    public void sameTitlesGoesByIdsInOrder() {
        java.util.List<String[]> a = java.util.Arrays.asList(t("tm1"), t("ts2")), b = java.util.Arrays.asList(t("tm1"), t("ts2"));
        assertEquals(true, Today.sameTitles(a, b));
        assertEquals(false, Today.sameTitles(a, java.util.Arrays.asList(t("ts2"), t("tm1"))));
        assertEquals(false, Today.sameTitles(a, java.util.Collections.singletonList(t("tm1"))));
        assertEquals(true, Today.sameTitles(null, null));
        assertEquals(false, Today.sameTitles(a, null));
    }

    @Test
    public void freshRecommendationsWaitForTheMarksToStopBriefly() {
        assertEquals(2000, Charts.MARK_QUIET_MS);
    }

    @Test
    public void theCapsulesLeadingEdgeSpringsFirst() {
        float[] right = Kit.edgeStiffness(true), left = Kit.edgeStiffness(false);
        org.junit.Assert.assertTrue(right[1] > right[0]);       // moving right: the right edge leads
        org.junit.Assert.assertTrue(left[0] > left[1]);         // moving left: the left edge leads
    }
}
