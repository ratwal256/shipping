package dk.nuuday.smrbo.shipping.model.shipment.store;

public enum StoreShipmentStatus {
    NEW,
    CREATED,
    WAITING_FOR_PICKUP,
    IN_TRANSIT,
    DELIVERED,
    RETURNED_TO_SENDER,
    CANCELLED,
    UNPACKING,
    COMPLETED
}
