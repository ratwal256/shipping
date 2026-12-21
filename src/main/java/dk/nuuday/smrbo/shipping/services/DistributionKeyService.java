package dk.nuuday.smrbo.shipping.services;

import dk.nuuday.smrbo.platform.rest.security.AuthenticationService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.shipping.entities.DistributionKey;
import dk.nuuday.smrbo.shipping.entities.DistributionKeyValue;
import dk.nuuday.smrbo.shipping.mappers.DistributionKeyResponseMapper;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyCreateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyCreateResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyListResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyRemoveResponse;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyType;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyUpdateRequest;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyUpdateResponse;
import dk.nuuday.smrbo.shipping.repositories.DistributionKeyRepository;
import dk.nuuday.smrbo.shipping.services.facade.StoreServiceFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class DistributionKeyService {
    private final DistributionKeyRepository distributionKeyRepository;
    private final AuthenticationService authenticationService;
    private final StoreServiceFacade storeServiceFacade;
    private final DistributionKeyResponseMapper keyResponseMapper;


    public DistributionKeyListResponse listDistributionKeys(final String distributionKeyName, DistributionKeyType keyType, final Integer pageNumber,
                                                            final Integer pageSize,
                                                            final String trackingId) {

        final var page = PageRequest.of(pageNumber, pageSize);

        var results = distributionKeyRepository.listDistributionKeys(convertSearchTerm(distributionKeyName), keyType, page);
        if (results.getContent().isEmpty()) {
            return DistributionKeyListResponse.builder()
                .trackingId(trackingId)
                .result(Result.SUCCESS)
                .message("No records found matching criteria.")
                .distributionKeyResponses(Collections.emptyList())
                .build();
        }
        var response = DistributionKeyListResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .distributionKeyResponses(new ArrayList<>())
            .pageNumber(results.getNumber())
            .pageSize(results.getSize())
            .totalNumberOfItems(results.getTotalElements())
            .totalNumberOfPages(results.getTotalPages())
            .lastPage(results.isLast())
            .build();

        results.getContent().forEach(distributionKey -> response.getDistributionKeyResponses().add(keyResponseMapper.toDistributionKeyResponse(distributionKey)));
        return response;
    }

    public DistributionKeyListResponse getDistributionKey(final Long id, final String trackingId) throws InputErrorException {
        var distributionKey = requireOne(id);
        return DistributionKeyListResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .distributionKeyResponses(List.of(keyResponseMapper.toDistributionKeyResponse(distributionKey)))
            .pageNumber(1)
            .pageSize(1)
            .totalNumberOfItems(1)
            .totalNumberOfPages(1)
            .lastPage(true)
            .build();
    }

    @Transactional
    public DistributionKeyCreateResponse createDistributionKey(final DistributionKeyCreateRequest request, final String trackingId) throws InputErrorException {
        log.info(">>> createDistributionKey");
        checkDistributionKeyANdTypeName(request);
        if (request.getType() == DistributionKeyType.STORE) {
            var stores = storeServiceFacade.getStores();
            final var storeDistributionKey = new DistributionKey();
            BeanUtils.copyProperties(request, storeDistributionKey);
            stores.forEach(store -> {
                var distributionKeyValue = DistributionKeyValue.builder()
                    .key(store.getAoId().toString())
                    .value(BigDecimal.valueOf(0))
                    .build();
                storeDistributionKey.getDistributionKeyValues().add(distributionKeyValue);
                distributionKeyValue.setDistributionKeyId(storeDistributionKey);
            });
            addDistributionKeyUpdates(storeDistributionKey);
            var dbDistributionKey = saveDistributionKey(storeDistributionKey);
            return createAddDistributionKeyResponse(trackingId, dbDistributionKey);
        } else if (request.getType() == DistributionKeyType.WEEK) {
            var weekdays = Arrays.asList(DayOfWeek.values());
            final var weekDistributionKey = new DistributionKey();
            BeanUtils.copyProperties(request, weekDistributionKey);
            weekdays.forEach(day -> {
                var distributionKeyValue = DistributionKeyValue.builder()
                    .key(day.toString())
                    .value(BigDecimal.valueOf(0))
                    .build();
                weekDistributionKey.getDistributionKeyValues().add(distributionKeyValue);
                distributionKeyValue.setDistributionKeyId(weekDistributionKey);
            });

            addDistributionKeyUpdates(weekDistributionKey);
            var dbDistributionKey = saveDistributionKey(weekDistributionKey);
            return createAddDistributionKeyResponse(trackingId, dbDistributionKey);
        }
        log.info("<<< createDistributionKey distribution key");
        throw new InputErrorException("Error while creating the distribution key :" + request.getName() + " " + request.getType() + ".");
    }


    @Transactional
    public DistributionKeyUpdateResponse updateDistributionKey(final Long id, final DistributionKeyUpdateRequest request, final String trackingId) throws InputErrorException {
        log.info(">>> updateDistributionKey");
        DistributionKey bean = requireOne(id);
        checkDistributionKeyValue(request, bean);
        if (request.getName() != null) {
            bean.setName(request.getName());
        }
        if (request.getNote() != null) {
            bean.setNote(request.getNote());
        }
        request.getDistributionKeyValues().forEach(requestKeyValue -> {
            var beanKeyValue = bean.getDistributionKeyValues().stream().filter(keyValue -> requestKeyValue.getKey().equals(keyValue.getKey())).findFirst();
            if (beanKeyValue.isPresent()) {
                beanKeyValue.get().setValue(requestKeyValue.getValue());
            } else {
                var newKeyValue = DistributionKeyValue.builder()
                    .distributionKeyId(bean)
                    .key(requestKeyValue.getKey())
                    .value(requestKeyValue.getValue())
                    .build();
                bean.getDistributionKeyValues().add(newKeyValue);
            }
        });
        bean.setUpdatedAt(LocalDateTime.now());
        var distributionKey = distributionKeyRepository.save(bean);
        log.debug("Update distribution key {}", distributionKey);
        return updateAddDistributionKeyResponse(trackingId, distributionKey);
    }

    public DistributionKeyRemoveResponse deleteDistributionKey(Long id, final String trackingId) throws InputErrorException {
        requireOne(id);
        distributionKeyRepository.deleteById(id);
        return DistributionKeyRemoveResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .message("Distribution key removed.")
            .build();
    }

    private void addDistributionKeyUpdates(DistributionKey weekDistributionKey) {
        weekDistributionKey.setCreatedBy(authenticationService.getLoggedInUsername());
        weekDistributionKey.setUpdatedBy(authenticationService.getLoggedInUsername());
        weekDistributionKey.setCreatedAt(LocalDateTime.now());
        weekDistributionKey.setUpdatedAt(LocalDateTime.now());
    }

    private DistributionKeyCreateResponse createAddDistributionKeyResponse(String trackingId, DistributionKey distributionKey) {
        return DistributionKeyCreateResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .message("Distribution key created.")
            .distributionKey(keyResponseMapper.toDistributionKeyResponse(distributionKey))
            .build();
    }

    private DistributionKeyUpdateResponse updateAddDistributionKeyResponse(String trackingId, DistributionKey distributionKey) {
        return DistributionKeyUpdateResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .message("Distribution key updated.")
            .distributionKey(keyResponseMapper.toDistributionKeyResponse(distributionKey))
            .build();
    }

    private DistributionKey requireOne(Long id) throws InputErrorException {
        return distributionKeyRepository.findById(id)
            .orElseThrow(() -> new InputErrorException("Record not found: " + id));
    }

    public DistributionKey saveDistributionKey(final DistributionKey distributionKey) {
        log.info("DB save distribution keys");
        var dbDistributionKey = distributionKeyRepository.save(distributionKey);
        log.info("distributionKey id {}", dbDistributionKey.getId());
        return dbDistributionKey;
    }

    private void checkDistributionKeyANdTypeName(final DistributionKeyCreateRequest request) throws InputErrorException {
        var dbDistributionKeys = distributionKeyRepository.findAllByNameAndAndType(request.getName(), request.getType());
        if (!dbDistributionKeys.isEmpty()) {
            throw new InputErrorException("Duplicate distributionKey name and type :" + request.getName() + " " + request.getType() + ".");
        }
    }

    private void checkDistributionKeyValue(final DistributionKeyUpdateRequest request, DistributionKey distributionKey) throws InputErrorException {
        var type = distributionKey.getType();
        var weekDays = Arrays.stream(DayOfWeek.values()).map(Enum::toString).toList();
        if (type == DistributionKeyType.WEEK) {
            for (dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyValue distributionKeyValue : request.getDistributionKeyValues()) {
                if (!weekDays.contains(distributionKeyValue.getKey())) {
                    throw new InputErrorException("Invalid Key value :" + distributionKeyValue + " for type " + type + ".");
                }
            }
        } else if (type == DistributionKeyType.STORE) {
            for (dk.nuuday.smrbo.shipping.model.distribution.DistributionKeyValue distributionKeyValue : request.getDistributionKeyValues()) {
                if (weekDays.contains(distributionKeyValue.getKey())) {
                    throw new InputErrorException("Invalid Key value :" + distributionKeyValue + " for type " + type + ".");
                }
            }
        }
    }

    @Nullable
    private static String convertSearchTerm(String input) {
        if (input != null) {
            return "%" + input + "%";
        }
        return null;
    }
}
