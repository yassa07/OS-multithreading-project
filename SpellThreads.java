public class SpellThreads {
    static final int DICT_SIZE = 30000;
    static final int CORPUS_SIZE = 90000;
    static final int ALPHA = 26;

    static String[] dictionary = new String[DICT_SIZE];
    static int[] dictLength = new int[DICT_SIZE];
    static String[] corpus = new String[CORPUS_SIZE];

    static long[] partialDistance;
    static long[] partialCorrected;
    static long[] partialChecksum;

    static String generateWord(int seed) {
        int x = seed * 0x9E3779B1 + 1;
        int len = 5 + (seed % 5);
        char[] w = new char[len];
        for (int k = 0; k < len; k++) {
            x = x * 1664525 + 1013904223;
            w[k] = (char) ('a' + ((x >>> 16) % ALPHA));
        }
        return new String(w);
    }

    static int editDistance(String a, String b) {
        int la = a.length();
        int lb = b.length();
        int[] prev = new int[lb + 1];
        int[] cur = new int[lb + 1];
        for (int j = 0; j <= lb; j++) prev[j] = j;
        for (int i = 1; i <= la; i++) {
            cur[0] = i;
            for (int j = 1; j <= lb; j++) {
                int cost = (a.charAt(i - 1) == b.charAt(j - 1)) ? 0 : 1;
                int del = prev[j] + 1;
                int ins = cur[j - 1] + 1;
                int sub = prev[j - 1] + cost;
                int best = del < ins ? del : ins;
                if (sub < best) best = sub;
                cur[j] = best;
            }
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[lb];
    }

    static class Worker extends Thread {
        private final int start;
        private final int end;
        private final int slot;

        Worker(int start, int end, int slot) {
            this.start = start;
            this.end = end;
            this.slot = slot;
        }

        public void run() {
            long totalDistance = 0;
            long corrected = 0;
            long checksum = 0;

            for (int i = start; i < end; i++) {
                String word = corpus[i];
                int wlen = word.length();
                char first = word.charAt(0);
                int bestDist = 99;
                int bestIndex = -1;
                for (int d = 0; d < DICT_SIZE; d++) {
                    if (dictionary[d].charAt(0) != first) continue;
                    int diff = dictLength[d] - wlen;
                    if (diff > 1 || diff < -1) continue;
                    int dist = editDistance(word, dictionary[d]);
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestIndex = d;
                        if (dist == 0) break;
                    }
                }
                totalDistance += bestDist;
                if (bestDist > 0) corrected++;
                checksum += (long) bestIndex * 31 + bestDist;
            }

            partialDistance[slot] = totalDistance;
            partialCorrected[slot] = corrected;
            partialChecksum[slot] = checksum;
        }
    }

    public static void main(String[] args) throws InterruptedException {
        int threadCount = (args.length > 0) ? Integer.parseInt(args[0]) : 2;
        if (threadCount < 1) threadCount = 1;

        for (int i = 0; i < DICT_SIZE; i++) {
            dictionary[i] = generateWord(i);
            dictLength[i] = dictionary[i].length();
        }
        for (int i = 0; i < CORPUS_SIZE; i++) {
            int base = i % DICT_SIZE;
            String w = dictionary[base];
            if (i % 20 == 0) {
                int len = w.length();
                int pos = (i * 7) % len;
                char[] chars = w.toCharArray();
                chars[pos] = (char) ('a' + ((i * 13) % ALPHA));
                w = new String(chars);
            }
            corpus[i] = w;
        }

        partialDistance = new long[threadCount];
        partialCorrected = new long[threadCount];
        partialChecksum = new long[threadCount];

        int chunk = CORPUS_SIZE / threadCount;
        Worker[] workers = new Worker[threadCount];

        long t0 = System.nanoTime();
        for (int t = 0; t < threadCount; t++) {
            int start = t * chunk;
            int end = (t == threadCount - 1) ? CORPUS_SIZE : (t + 1) * chunk;
            workers[t] = new Worker(start, end, t);
            workers[t].start();
        }
        for (int t = 0; t < threadCount; t++)
            workers[t].join();
        long t1 = System.nanoTime();

        long totalDistance = 0;
        long corrected = 0;
        long checksum = 0;
        for (int t = 0; t < threadCount; t++) {
            totalDistance += partialDistance[t];
            corrected += partialCorrected[t];
            checksum += partialChecksum[t];
        }

        System.out.println("threads=" + threadCount);
        System.out.println("dict=" + DICT_SIZE);
        System.out.println("corpus=" + CORPUS_SIZE);
        System.out.printf("compute_seconds=%.4f%n", (t1 - t0) / 1e9);
        System.out.println("corrected=" + corrected);
        System.out.println("total_distance=" + totalDistance);
        System.out.println("checksum=" + checksum);
    }
}
