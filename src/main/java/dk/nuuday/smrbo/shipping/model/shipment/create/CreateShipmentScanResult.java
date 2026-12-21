package dk.nuuday.smrbo.shipping.model.shipment.create;

public enum CreateShipmentScanResult {
    ITEM_FOUND,
    ITEM_UNIT_FOUND,
    SCAN_SERIAL_NO,
    SCAN_IMEI_NO,
    UNKNOWN_ITEM,
    UNKNOWN_IMEI,
    ITEM_NOT_PENDING_SHIPMENT
}
