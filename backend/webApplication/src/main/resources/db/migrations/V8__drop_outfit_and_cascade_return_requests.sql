-- V8__drop_outfit_and_cascade_return_requests.sql
-- 1) Bo bang outfit_recommendation: chua co tinh nang nao dung, va cot
--    recommended_variant_ids luu nhieu id trong 1 o (vi pham dang chuan 1).
--    Neu sau nay lam goi y phoi do, tao bang noi rieng (recommendation_id, variant_id).
-- 2) return_requests tro toi order_items nhung thieu ON DELETE CASCADE, nen xoa
--    vinh vien user hoac don hang co yeu cau tra hang se bi loi khoa ngoai.

DROP TABLE IF EXISTS outfit_recommendation;

ALTER TABLE return_requests
    DROP FOREIGN KEY FKku9t1gdmxev2m45dy78wrtc9a;

ALTER TABLE return_requests
    ADD CONSTRAINT fk_return_requests_order_item
        FOREIGN KEY (order_item_id) REFERENCES order_items (id) ON DELETE CASCADE;
