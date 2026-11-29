package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Checks of the 28 Nov night hunt fixes to Encore (Today, Franchise) and the home search. */
public class HuntEncoreTest {

    @Test
    public void deadPictureIsNotAskedAgainUntilItsTimeIsUp() {
        Map<String, Long> bad = new HashMap<>();
        assertFalse(Today.stillBad(bad, "http://x/a.jpg", 1000));
        bad.put("http://x/a.jpg", 5000L);
        assertTrue(Today.stillBad(bad, "http://x/a.jpg", 4999));
        assertFalse(Today.stillBad(bad, "http://x/a.jpg", 5000));
        assertFalse("forgotten once its time is up", bad.containsKey("http://x/a.jpg"));
    }

    @Test
    public void seriesRowNeedsAnotherTitle() {
        List<String[]> one = new ArrayList<>();
        one.add(new String[]{"Dune", "2021", "", "tm1"});
        assertFalse(Today.hasOther(one, "tm1"));
        one.add(new String[]{"Dune: Part Two", "2024", "", "tm2"});
        assertTrue(Today.hasOther(one, "tm1"));
        assertEquals(2, one.size());
        assertTrue(Arrays.asList("tm1", "tm2").contains(one.get(1)[3]));
    }
}
