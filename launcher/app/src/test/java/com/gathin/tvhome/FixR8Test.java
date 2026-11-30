package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;

/** Kept files keep the newest text and stay gone once deleted. */
public class FixR8Test {

    private static File keptDir() throws Exception {
        File cache = Files.createTempDirectory("kept-test").toFile();
        Connections.Kept.at(cache);
        return new File(cache, "kept");
    }

    @Test
    public void aSecondTextAskedForWithinTheWaitIsTheOneWritten() throws Exception {
        File d = keptDir();
        Connections.Kept.later("lists-a.json", () -> "old");
        Connections.Kept.later("lists-a.json", () -> "new");
        Connections.Kept.write("lists-a.json");
        assertEquals("new", new String(Files.readAllBytes(new File(d, "lists-a.json").toPath()), "UTF-8"));
    }

    @Test
    public void aDeleteDropsTheWriteStillWaiting() throws Exception {
        File d = keptDir();
        Connections.Kept.later("lists-b.json", () -> "text");
        Connections.Kept.delete("lists-b.json");
        Connections.Kept.write("lists-b.json");     // what the waiting write does when its time comes
        assertFalse(new File(d, "lists-b.json").exists());
    }

    @Test
    public void aWriteAskedForAfterADeleteStillHappens() throws Exception {
        File d = keptDir();
        Connections.Kept.delete("lists-c.json");
        Connections.Kept.later("lists-c.json", () -> "again");
        Connections.Kept.write("lists-c.json");
        assertTrue(new File(d, "lists-c.json").exists());
    }
}
