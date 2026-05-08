package ru.mephi.lottery.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Криптостойкая генерация лотерейной комбинации без повторов.
 * Алгоритм: частичное Fisher-Yates shuffle на массиве 1..maxNumber.
 */
public class CombinationGenerator {

    private final SecureRandom random;

    public CombinationGenerator() {
        this.random = new SecureRandom();
    }

    public CombinationGenerator(SecureRandom random) {
        this.random = random;
    }

    public List<Integer> generate(int combinationSize, int maxNumber) {
        if (combinationSize < 1 || maxNumber < combinationSize) {
            throw new IllegalArgumentException("invalid combination/max parameters");
        }
        int[] pool = new int[maxNumber];
        for (int i = 0; i < maxNumber; i++) pool[i] = i + 1;

        for (int i = 0; i < combinationSize; i++) {
            int j = i + random.nextInt(maxNumber - i);
            int tmp = pool[i]; pool[i] = pool[j]; pool[j] = tmp;
        }
        List<Integer> out = new ArrayList<>(combinationSize);
        for (int i = 0; i < combinationSize; i++) out.add(pool[i]);
        Collections.sort(out);
        return List.copyOf(out);
    }
}
