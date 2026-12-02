package com.example.webApplication.Service;

/** Noi duy nhat doi ton kho (proposal 6.2). */
public interface InventoryService {

    /** Tru ton khi dat hang. Nem InsufficientStockException neu khong du. */
    void decrease(long variantId, int quantity);

    /** Cong lai ton khi huy don. */
    void restore(long variantId, int quantity);

    /** Dat ton ban dau cho bien the moi tao. */
    void initStock(long variantId, int quantity);
}
