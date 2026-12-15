#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#define DICT_SIZE    30000
#define CORPUS_SIZE  90000
#define MAX_LEN      16
#define ALPHA        26

typedef struct {
    char word[MAX_LEN];
    int length;
} entry_t;

static entry_t dictionary[DICT_SIZE];
static char corpus[CORPUS_SIZE][MAX_LEN];

static double now_seconds(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return ts.tv_sec + ts.tv_nsec / 1e9;
}

static void generate_word(int seed, char *out, int *out_len) {
    unsigned int x = (unsigned int)seed * 2654435761u + 1u;
    int len = 5 + (seed % 5);
    for (int k = 0; k < len; k++) {
        x = x * 1664525u + 1013904223u;
        out[k] = (char)('a' + ((x >> 16) % ALPHA));
    }
    out[len] = '\0';
    *out_len = len;
}

static int edit_distance(const char *a, const char *b) {
    int la = (int)strlen(a), lb = (int)strlen(b);
    int prev[MAX_LEN + 1], cur[MAX_LEN + 1];
    for (int j = 0; j <= lb; j++) prev[j] = j;
    for (int i = 1; i <= la; i++) {
        cur[0] = i;
        for (int j = 1; j <= lb; j++) {
            int cost = (a[i - 1] == b[j - 1]) ? 0 : 1;
            int del = prev[j] + 1;
            int ins = cur[j - 1] + 1;
            int sub = prev[j - 1] + cost;
            int best = del < ins ? del : ins;
            if (sub < best) best = sub;
            cur[j] = best;
        }
        for (int j = 0; j <= lb; j++) prev[j] = cur[j];
    }
    return prev[lb];
}

int main(void) {
    int lengths[DICT_SIZE];
    for (int i = 0; i < DICT_SIZE; i++) {
        generate_word(i, dictionary[i].word, &lengths[i]);
        dictionary[i].length = lengths[i];
    }

    for (int i = 0; i < CORPUS_SIZE; i++) {
        int base = i % DICT_SIZE;
        strcpy(corpus[i], dictionary[base].word);
        if (i % 20 == 0) {
            int len = dictionary[base].length;
            int pos = (i * 7) % len;
            corpus[i][pos] = (char)('a' + ((i * 13) % ALPHA));
        }
    }

    long total_distance = 0;
    long corrected = 0;
    long checksum = 0;

    double t0 = now_seconds();
    for (int i = 0; i < CORPUS_SIZE; i++) {
        const char *word = corpus[i];
        int wlen = (int)strlen(word);
        char first = word[0];
        int best_dist = 99;
        int best_index = -1;
        for (int d = 0; d < DICT_SIZE; d++) {
            if (dictionary[d].word[0] != first) continue;
            int diff = dictionary[d].length - wlen;
            if (diff > 1 || diff < -1) continue;
            int dist = edit_distance(word, dictionary[d].word);
            if (dist < best_dist) {
                best_dist = dist;
                best_index = d;
                if (dist == 0) break;
            }
        }
        total_distance += best_dist;
        if (best_dist > 0) corrected++;
        checksum += (long)best_index * 31 + best_dist;
    }
    double t1 = now_seconds();

    printf("dict=%d\n", DICT_SIZE);
    printf("corpus=%d\n", CORPUS_SIZE);
    printf("compute_seconds=%.4f\n", t1 - t0);
    printf("corrected=%ld\n", corrected);
    printf("total_distance=%ld\n", total_distance);
    printf("checksum=%ld\n", checksum);
    return 0;
}
