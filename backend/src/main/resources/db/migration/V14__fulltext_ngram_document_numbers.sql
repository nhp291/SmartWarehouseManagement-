-- ============================================================
-- V14: MySQL 8.0 FULLTEXT ngram indexes on document numbers,
--      categories, and units so suffix/substring queries like
--      "0073" find "GI-2026-0073" via inverted index (no full scan).
-- ============================================================

ALTER TABLE purchase_orders
    ADD FULLTEXT INDEX ft_po_number (po_number) WITH PARSER ngram;

ALTER TABLE goods_receipts
    ADD FULLTEXT INDEX ft_gr_number (receipt_number) WITH PARSER ngram;

ALTER TABLE sales_orders
    ADD FULLTEXT INDEX ft_so_number (so_number) WITH PARSER ngram;

ALTER TABLE goods_issues
    ADD FULLTEXT INDEX ft_gi_number (issue_number) WITH PARSER ngram;

ALTER TABLE stocktakes
    ADD FULLTEXT INDEX ft_st_number (stocktake_number) WITH PARSER ngram;

ALTER TABLE stock_adjustments
    ADD FULLTEXT INDEX ft_adj_number (adjustment_number) WITH PARSER ngram;

ALTER TABLE stock_transfers
    ADD FULLTEXT INDEX ft_tr_number (transfer_number) WITH PARSER ngram;

ALTER TABLE categories
    ADD FULLTEXT INDEX ft_categories_search (code, name) WITH PARSER ngram;

ALTER TABLE units
    ADD FULLTEXT INDEX ft_units_search (code, name) WITH PARSER ngram;
