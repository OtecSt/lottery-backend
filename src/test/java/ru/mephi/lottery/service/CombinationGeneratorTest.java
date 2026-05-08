package ru.mephi.lottery.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CombinationGeneratorTest {

    private final CombinationGenerator gen = new CombinationGenerator();

    @Test
    void generates_correct_size() {
        List<Integer> out = gen.generate(6, 49);
        assertEquals(6, out.size());
    }

    @Test
    void numbers_are_unique() {
        for (int i = 0; i < 100; i++) {
            List<Integer> out = gen.generate(6, 49);
            assertEquals(out.size(), new HashSet<>(out).size(),
                    "expected uniqueness on attempt " + i + ", got " + out);
        }
    }

    @Test
    void numbers_are_within_range() {
        for (int i = 0; i < 100; i++) {
            List<Integer> out = gen.generate(7, 100);
            for (int n : out) {
                assertTrue(n >= 1 && n <= 100, "out of range: " + n);
            }
        }
    }

    @Test
    void numbers_are_sorted_ascending() {
        for (int i = 0; i < 50; i++) {
            List<Integer> out = gen.generate(6, 49);
            for (int j = 1; j < out.size(); j++) {
                assertTrue(out.get(j - 1) < out.get(j),
                        "not sorted: " + out);
            }
        }
    }

    @Test
    void rejects_invalid_parameters() {
        assertThrows(IllegalArgumentException.class, () -> gen.generate(0, 49));
        assertThrows(IllegalArgumentException.class, () -> gen.generate(6, 5));
    }

    @Test
    void edge_case_full_pool() {
        List<Integer> out = gen.generate(5, 5);
        assertEquals(List.of(1, 2, 3, 4, 5), out);
    }
}
