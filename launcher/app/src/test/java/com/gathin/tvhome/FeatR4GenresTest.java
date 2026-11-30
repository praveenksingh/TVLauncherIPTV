package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Every genre the source has is in Encore: a list for each, a shelf of all of them, names for each code. */
public class FeatR4GenresTest {

    /** The source's genre codes, as its genres query gave them on 30 Nov 2026. */
    private static final List<String> SOURCE = Arrays.asList("act", "ani", "cmy", "crm", "doc", "drm", "eur", "fml", "fnt",
            "hrr", "hst", "msc", "rly", "rma", "scf", "spt", "trl", "war", "wsn");

    private static List<String[]> genreLists() {
        List<String[]> out = new ArrayList<>();
        for (String[] cat : Charts.CATS) if ("genre".equals(cat[2])) out.add(cat);
        return out;
    }

    @Test
    public void everySourceGenreHasOneListAndAName() {
        Set<String> codes = new HashSet<>();
        for (String[] cat : genreLists()) {
            String code = cat[0].substring(2);
            assertTrue(cat[0] + " twice", codes.add(code));
            assertTrue(cat[4].contains("genres: [\"" + code + "\"]"));
            assertNotNull(code, Charts.genreName(code));
        }
        assertEquals(new HashSet<>(SOURCE), codes);
    }

    @Test
    public void theOldDefaultsAreKeptAndTheNewListsStartOff() {
        Set<String> on = new HashSet<>();
        for (String[] cat : genreLists()) if ("1".equals(cat[5])) on.add(cat[0]);
        assertEquals(new HashSet<>(Arrays.asList("g_act", "g_cmy", "g_drm", "g_trl", "g_scf", "g_doc")), on);
    }

    @Test
    public void madeInEuropeIsCalledEuropeanAndSaysWhatItIs() {
        for (String[] cat : genreLists()) {
            if (!cat[0].equals("g_eur")) continue;
            assertEquals("European", cat[1]);
            assertEquals("Made in Europe", cat[3]);
            return;
        }
        throw new AssertionError("no European list");
    }

    @Test
    public void theShelfHoldsEveryGenreByName() {
        List<Integer> shelf = Charts.genreShelf(Charts.CATS, false);
        assertEquals(SOURCE.size(), shelf.size());
        for (int i = 1; i < shelf.size(); i++)
            assertTrue(Charts.CATS[shelf.get(i - 1)][1].compareTo(Charts.CATS[shelf.get(i)][1]) < 0);
        for (int i : shelf) assertEquals("genre", Charts.CATS[i][2]);
        assertEquals("Action", Charts.CATS[shelf.get(0)][1]);
    }

    @Test
    public void aChildsProfileGetsNoShelf() {
        assertTrue(Charts.genreShelf(Charts.CATS, true).isEmpty());
    }

    @Test
    public void aGenrePillIsContentNotASeeAll() {
        assertTrue(Today.seeAllRow(new int[]{0, 40}));                    // a list's heading row
        assertFalse(Today.seeAllRow(new int[]{0, 40, Today.SHELF}));      // the same list's pill
        assertFalse(Today.seeAllRow(new int[]{-3, 1}));                   // a mood tile
        assertFalse(Today.seeAllRow("words"));
    }
}
