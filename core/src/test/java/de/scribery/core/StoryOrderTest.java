package de.scribery.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class StoryOrderTest {
    private static final List<List<String>> STORIES = StoryOrder.group(
            List.of("a", "b", "c", "d", "e"),
            List.of("John 1:1a", "John 1:1b", "John 1:5", "John 1:6", "John 1:21b"));

    @Test
    void groupsByStory() {
        assertEquals(List.of(List.of("a", "b", "c"), List.of("d"), List.of("e")), STORIES);
        assertEquals(StoryOrder.storyOf("John 1:19-20"), StoryOrder.storyOf("John 1:21c"));
    }

    @Test
    void onlyTheFirstUnfinishedStoryAndEarlierPiecesSlightlyMore() {
        Random random = new Random(3);
        Map<String, Integer> count = new HashMap<>();
        for (int i = 0; i < 30_000; i++) count.merge(StoryOrder.pick(STORIES, id -> false, random), 1, Integer::sum);
        assertEquals(Set.of("a", "b", "c"), count.keySet());
        assertTrue(count.get("a") > count.get("b") && count.get("b") > count.get("c"));
        assertTrue(count.get("a") < 2 * count.get("c"));
    }

    @Test
    void movesOnWhenAStoryIsComplete() {
        assertEquals("d", StoryOrder.pick(STORIES, Set.of("a", "b", "c")::contains, new Random(1)));
        assertNull(StoryOrder.pick(STORIES, id -> true, new Random(1)));
    }
}
