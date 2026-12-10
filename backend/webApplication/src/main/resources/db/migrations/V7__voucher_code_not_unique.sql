-- Voucher duoc nhan dien bang id; code chi la nhan hien thi nen duoc phep trung.
ALTER TABLE vouchers DROP INDEX UK30ftp2biebbvpik8e49wlmady;

-- Bo hau to __deleted_<id> da them vao khi xoa mem (khong con can de tranh trung ma)
UPDATE vouchers
SET code = SUBSTRING_INDEX(code, '__deleted_', 1)
WHERE deleted_at IS NOT NULL AND code LIKE '%\_\_deleted\_%';
