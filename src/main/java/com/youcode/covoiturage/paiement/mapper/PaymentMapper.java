package com.youcode.covoiturage.paiement.mapper;

import org.mapstruct.Mapper;

import com.youcode.covoiturage.config.MapStructConfig;
import com.youcode.covoiturage.paiement.dto.PaymentResponse;
import com.youcode.covoiturage.paiement.entity.Payment;

@Mapper(config = MapStructConfig.class)
public interface PaymentMapper {

  PaymentResponse toResponse(Payment payment);
}
