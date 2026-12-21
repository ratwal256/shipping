package dk.nuuday.smrbo.shipping.services.facade;

import dk.nuuday.smrbo.model.postnord.Address;
import dk.nuuday.smrbo.model.postnord.BookShipmentRequest;
import dk.nuuday.smrbo.model.postnord.BookShipmentResponse;
import dk.nuuday.smrbo.model.postnord.Contact;
import dk.nuuday.smrbo.model.postnord.Item;
import dk.nuuday.smrbo.model.postnord.PackageItem;
import dk.nuuday.smrbo.model.postnord.Receiver;
import dk.nuuday.smrbo.model.postnord.Sender;
import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.postnord.PostNordApi;
import dk.nuuday.smrbo.shipping.entities.ShipmentAddress;
import io.micrometer.common.util.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpServerErrorException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static dk.nuuday.smrbo.model.postnord.BookShipmentRequest.BookingTypeEnum.ADHOC_PICKUP;

@Service
@Slf4j
@RequiredArgsConstructor
public class PostNordServiceFacade {

    private final PostNordApi postNordApi;

    public BookShipmentResponse bookShipment(final StoreDetails senderStore, Optional<StoreDetails> recipientStore, Optional<ShipmentAddress> recipientLocation) throws InternalErrorException {

        try {
            final var booking = new BookShipmentRequest();

            booking.setBookingType(ADHOC_PICKUP);
            booking.setSender(mapToSender(senderStore));

            final var packageItem = new PackageItem();
            final var postNordItem = new Item();
            postNordItem.setItemId("0");
            packageItem.addItemsItem(postNordItem);
            booking.setPackageItems(packageItem);

            recipientStore.ifPresent(store -> booking.setReceiver(mapToReceiver(store)));
            recipientLocation.ifPresent(location -> booking.setReceiver(mapToReceiver(location)));

            return postNordApi.bookShipment(booking);
        } catch (HttpServerErrorException e) {
            log.error("Error booking shipment", e);
            throw new InternalErrorException("Internal error booking shipment at Postnord");
        }
    }

    private Sender mapToSender(final StoreDetails store) {
        final var sender = new Sender();
        final var contact = new Contact();
        final var address = new Address();

        mapAddressFromStore(store, contact, address);

        sender.setAddress(address);
        sender.setContact(contact);

        return sender;
    }

    private Receiver mapToReceiver(final StoreDetails store) {
        final var receiver = new Receiver();
        final var contact = new Contact();
        final var address = new Address();

        mapAddressFromStore(store, contact, address);

        receiver.setAddress(address);
        receiver.setContact(contact);

        return receiver;
    }

    private Receiver mapToReceiver(final ShipmentAddress shipmentAddress) {
        final var receiver = new Receiver();
        final var contact = new Contact();
        final var address = new Address();

        mapAddressFromShipmentAddress(shipmentAddress, contact, address);

        receiver.setAddress(address);
        receiver.setContact(contact);

        return receiver;
    }

    private static void mapAddressFromStore(final StoreDetails store, final Contact contact, final Address address) {
        contact.setName(store.getName());
        contact.setEmail(store.getEmail());
        contact.setPhoneNumber(store.getPhone());

        address.setCity(store.getCity());
        address.setCountryCode("DK");
        address.setPostalCode(store.getPostal());

        final List<String> streets = new ArrayList<>();
        streets.add(store.getAddress1());
        if (StringUtils.isEmpty(store.getAddress2())) {
            streets.add(store.getAddress2());
        }

        address.setStreets(streets);
    }

    private static void mapAddressFromShipmentAddress(final ShipmentAddress shipmentAddress, final Contact contact, final Address address) {
        contact.setName(shipmentAddress.getName());
        contact.setEmail(shipmentAddress.getEmail());
        contact.setPhoneNumber(shipmentAddress.getPhone());

        address.setCity(shipmentAddress.getCity());
        address.setCountryCode("DK");
        address.setPostalCode(shipmentAddress.getPostal());

        final List<String> streets = new ArrayList<>();
        streets.add(shipmentAddress.getAddress1());
        if (StringUtils.isEmpty(shipmentAddress.getAddress2())) {
            streets.add(shipmentAddress.getAddress2());
        }

        address.setStreets(streets);
    }

}
