package com.iscms.backend.common.util;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import org.springframework.util.StringUtils;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Index-friendly search predicate builders for MySQL 8.0 (utf8mb4_unicode_ci + FULLTEXT ngram).
 * Avoids LOWER(col) wrappers (which disable B-Tree indexes) and escapes LIKE wildcards.
 */
public final class SearchCriteriaUtils {

    private static final char LIKE_ESCAPE = '\\';

    private SearchCriteriaUtils() {
    }

    /** Trim, collapse whitespace, and normalize Vietnamese Unicode to NFC. */
    public static String normalize(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        return Normalizer.normalize(collapsed, Normalizer.Form.NFC);
    }

    /** Escape SQL LIKE wildcards (\, %, _) so user input matches literally. */
    public static String escapeLike(String normalized) {
        return normalized
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    /** Prefix pattern 'kw%' — uses B-Tree index range scan in MySQL utf8mb4_unicode_ci. */
    public static String prefixPattern(String raw) {
        return escapeLike(normalize(raw)) + "%";
    }

    /** Contains pattern '%kw%' with escaped wildcards. */
    public static String containsPattern(String raw) {
        return "%" + escapeLike(normalize(raw)) + "%";
    }

    /**
     * Builds a safe MySQL FULLTEXT ngram BOOLEAN MODE query string (+token1* +token2*).
     * Strips special boolean operators so user punctuation never causes SQL syntax errors.
     */
    public static String fulltextBooleanQuery(String raw) {
        String norm = normalize(raw);
        if (norm.length() < 2) {
            return "";
        }
        String sanitized = norm.replaceAll("[+\\-><()~*\"@]+", " ").trim();
        if (sanitized.length() < 2) {
            return "";
        }
        String tokens = Arrays.stream(sanitized.split("\\s+"))
                .filter(t -> t.length() >= 2)
                .map(t -> "+" + t + "*")
                .collect(Collectors.joining(" "));
        return tokens;
    }

    /** B-Tree prefix LIKE predicate on an indexed code/number/name column (case-insensitive via utf8mb4_unicode_ci). */
    public static Predicate prefixLike(CriteriaBuilder cb, Expression<String> col, String raw) {
        return cb.like(col, prefixPattern(raw), LIKE_ESCAPE);
    }

    /** Escaped substring LIKE predicate for fallback on 1-char or non-fulltext columns. */
    public static Predicate containsLike(CriteriaBuilder cb, Expression<String> col, String raw) {
        return cb.like(col, containsPattern(raw), LIKE_ESCAPE);
    }

    /**
     * Hybrid index-backed search for single-column document numbers (PO/SO/GR/GI/ST/ADJ/TR):
     * Uses B-Tree prefix match OR FULLTEXT ngram MATCH(col) so both "GI-2026-0073" and "0073" match via index.
     */
    public static Predicate fulltext1OrPrefix(
            CriteriaBuilder cb,
            String raw,
            Expression<String> col1
    ) {
        String ftQuery = fulltextBooleanQuery(raw);
        Predicate prefix1 = prefixLike(cb, col1, raw);
        if (StringUtils.hasText(ftQuery)) {
            Expression<Double> score = cb.function("ft_match_1", Double.class, col1, cb.literal(ftQuery));
            return cb.or(prefix1, cb.greaterThan(score, 0.0));
        }
        return prefix1;
    }

    /**
     * Hybrid index-backed search for 2-column FULLTEXT ngram tables (categories, units).
     */
    public static Predicate fulltext2OrPrefix(
            CriteriaBuilder cb,
            String raw,
            Expression<String> col1,
            Expression<String> col2
    ) {
        String ftQuery = fulltextBooleanQuery(raw);
        Predicate prefix1 = prefixLike(cb, col1, raw);
        Predicate prefix2 = prefixLike(cb, col2, raw);
        if (StringUtils.hasText(ftQuery)) {
            Expression<Double> score = cb.function("ft_match_2", Double.class, col1, col2, cb.literal(ftQuery));
            return cb.or(prefix1, prefix2, cb.greaterThan(score, 0.0));
        }
        return cb.or(prefix1, prefix2);
    }

    /**
     * Hybrid index-backed search for tables with a 3-column FULLTEXT ngram index:
     * Uses B-Tree prefix match on col1/col2 OR FULLTEXT ngram MATCH(col1, col2, col3) for queries >= 2 chars.
     */
    public static Predicate fulltext3OrPrefix(
            CriteriaBuilder cb,
            String raw,
            Expression<String> col1,
            Expression<String> col2,
            Expression<String> col3
    ) {
        String ftQuery = fulltextBooleanQuery(raw);
        Predicate prefix1 = prefixLike(cb, col1, raw);
        Predicate prefix2 = prefixLike(cb, col2, raw);
        if (StringUtils.hasText(ftQuery)) {
            Expression<Double> score = cb.function("ft_match_3", Double.class, col1, col2, col3, cb.literal(ftQuery));
            return cb.or(prefix1, prefix2, cb.greaterThan(score, 0.0));
        }
        return cb.or(prefix1, prefix2);
    }

    /**
     * Hybrid index-backed search for tables with a 4-column FULLTEXT ngram index:
     * Uses B-Tree prefix match on col1/col2 OR FULLTEXT ngram MATCH(col1, col2, col3, col4) for queries >= 2 chars.
     */
    public static Predicate fulltext4OrPrefix(
            CriteriaBuilder cb,
            String raw,
            Expression<String> col1,
            Expression<String> col2,
            Expression<String> col3,
            Expression<String> col4
    ) {
        String ftQuery = fulltextBooleanQuery(raw);
        Predicate prefix1 = prefixLike(cb, col1, raw);
        Predicate prefix2 = prefixLike(cb, col2, raw);
        if (StringUtils.hasText(ftQuery)) {
            Expression<Double> score = cb.function("ft_match_4", Double.class, col1, col2, col3, col4, cb.literal(ftQuery));
            return cb.or(prefix1, prefix2, cb.greaterThan(score, 0.0));
        }
        return cb.or(prefix1, prefix2);
    }
}
