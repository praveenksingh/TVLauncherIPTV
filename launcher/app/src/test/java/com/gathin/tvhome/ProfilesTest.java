package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** Checks of added profiles, their stored list, sharing lists, and likes marking watched. `./gradlew testDebugUnitTest` */
public class ProfilesTest {

    @Test
    public void untouchedFamilyIsTheFixedProfiles() {
        List<String[]> all = Profiles.decode("");
        assertEquals(2, all.size());
        assertEquals("main", all.get(0)[0]);
        assertEquals(Profiles.ALL[0][1], all.get(0)[1]);
        assertEquals("profile_praveen", all.get(0)[3]);
        assertEquals("anaisha", all.get(1)[0]);
        assertEquals("1", all.get(1)[2]);
    }

    @Test
    public void storedListRoundTripsAndKeepsMainFirst() {
        List<String[]> all = Profiles.decode("");
        all.add(2, new String[]{"pabc", "Ravi", "0", "c2", "1"});
        List<String[]> back = Profiles.decode(Profiles.encode(all));
        assertEquals(3, back.size());
        assertEquals("pabc", back.get(2)[0]);
        assertEquals("c2", back.get(2)[3]);
        assertTrue(Profiles.shares(back.get(2)));
        // A list missing the main profile gets it back; a removed fixed profile stays removed.
        List<String[]> odd = Profiles.decode("pabc\tRavi\t0\tc2\t0");
        assertEquals("main", odd.get(0)[0]);
        assertEquals("pabc", odd.get(1)[0]);
        assertEquals(2, odd.size());
        assertNull(Profiles.find(odd, "anaisha"));
        // A list saved while the guest card existed loses it; everyone else stays.
        List<String[]> old = Profiles.decode("main\tPraveen\t0\t\t0\nguest\tGuest\t0\t\t0\npabc\tRavi\t0\tc2\t0");
        assertEquals(2, old.size());
        assertNull(Profiles.find(old, "guest"));
        assertEquals("pabc", old.get(1)[0]);
    }

    @Test
    public void mainKeepsTheOriginalSettingsFile() {
        assertEquals("tvhome", Profiles.file("main"));
        assertEquals("tvhome_anaisha", Profiles.file("anaisha"));
    }

    @Test
    public void onlyAGrownUpsOwnProfileCanShare() {
        assertFalse(Profiles.canShare(new String[]{"main", "M", "0", "", "1"}));
        assertFalse(Profiles.shares(new String[]{"pk", "Kid", "1", "", "1"}));
        assertTrue(Profiles.shares(new String[]{"pa", "Ann", "0", "", "1"}));
        assertFalse(Profiles.shares(new String[]{"pa", "Ann", "0", ""}));        // a fixed entry: its own lists
    }

    @Test
    public void namesAreCleanedAndCapped() {
        assertEquals("Ravi Kumar", Profiles.cleanName("  Ravi\t\nKumar "));
        assertEquals("", Profiles.cleanName("   "));
        assertEquals(20, Profiles.cleanName("abcdefghijklmnopqrstuvwxyz").length());
        assertEquals("R", Profiles.initial("ravi"));
    }

    @Test
    public void newIdsAreUniqueAndTheFamilyHasAnEnd() {
        List<String[]> all = Profiles.decode("");
        String id = Profiles.newId(all, 1000);
        all.add(new String[]{id, "A", "0", "", "0"});
        assertNotEquals(id, Profiles.newId(all, 1000));
        assertTrue(Profiles.canAdd(all));
        for (int i = 0; i < 3; i++) all.add(new String[]{"x" + i, "X", "0", "", "0"});
        assertFalse(Profiles.canAdd(all));          // six people
    }

    @Test
    public void picturesHaveNamesAndColours() {
        assertEquals("Photo 1", Profiles.pictureName("profile_praveen"));
        assertEquals("Green initials", Profiles.pictureName("c2"));
        assertEquals(-1, Profiles.colourOf("c9"));
        assertEquals(-1, Profiles.colourOf("profile_anaisha"));
    }

    @Test
    public void picturesShrinkToFitTheRow() {
        assertEquals(150, Profiles.pictureDp(3));
        assertEquals(150, Profiles.pictureDp(4));
        for (int n = 1; n <= 7; n++) {
            int width = n * (Profiles.pictureDp(n) + 10 + 2 * Profiles.cardPadDp(n));
            assertTrue("cards fit for " + n, width <= 900);
            assertTrue(Profiles.pictureDp(n) >= 80);
        }
    }

    @Test
    public void likeOrDislikeAlsoMarksWatched() {
        int liked = Library.marked(0, Library.LIKED);
        assertTrue((liked & Library.WATCHED) != 0);
        int disliked = Library.marked(Library.WATCHLIST, Library.DISLIKED);
        assertEquals(Library.WATCHLIST | Library.DISLIKED | Library.WATCHED, disliked);
        // Taking the like away keeps it watched.
        assertEquals(Library.WATCHED, Library.marked(liked, Library.LIKED));
        // Liked and disliked still cannot both be set.
        assertEquals(Library.DISLIKED | Library.WATCHED, Library.marked(liked, Library.DISLIKED));
        // Marking watched on its own, or the watchlist, is unchanged.
        assertEquals(Library.WATCHED, Library.marked(0, Library.WATCHED));
        assertEquals(Library.WATCHLIST, Library.marked(0, Library.WATCHLIST));
    }
}
