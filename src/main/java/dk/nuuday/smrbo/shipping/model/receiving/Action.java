package dk.nuuday.smrbo.shipping.model.receiving;

public enum Action {
    ADD_TO_STOCK,
    SCAN_SERIAL_NO,
    UNKNOWN_ITEM,
    DUPLICATE_ITEM,
    UNEXPECTED_ITEM,
    UNEXPECTED_IMEI,
    UNKNOWN_IMEI,
    ERROR_TOO_MANY_ITEMS
}
