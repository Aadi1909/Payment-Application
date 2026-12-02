package com.major.transaction_service.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.major.transaction_service.dao.TransactionDao;
import com.major.transaction_service.dao.WalletInterface;
import com.major.transaction_service.dto.TransactionCreateRequest;
import com.major.transaction_service.models.Transaction;
import com.major.transaction_service.models.TransactionStatus;
import feign.FeignException;
import org.json.simple.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TransactionService {

    @Autowired
    TransactionDao transactionDao;

    @Autowired
    WalletInterface walletInterface;

    @Autowired
    KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    UserDirectory userDirectory;

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    private ObjectMapper objectMapper = new ObjectMapper();

    public String transact(TransactionCreateRequest transactionCreateRequest, String senderId) throws JsonProcessingException {
        Transaction transaction = Transaction.builder()
                .senderId(senderId)
                .receiverId(transactionCreateRequest.getReceiverId())
                .amount(transactionCreateRequest.getAmount())
                .reason(transactionCreateRequest.getReason())
                .transactionStatus(TransactionStatus.PENDING)
                .externalTransactionId(UUID.randomUUID().toString())
                .build();

        transactionDao.save(transaction);


        TransactionStatus transactionStatus;

        // Update wallets through wallet-service (Feign + Eureka).
        // Feign throws FeignException on any 4xx/5xx instead of returning it,
        // so the failure path has to be handled in a catch block.
        try {
            ResponseEntity<String> responseEntity = this.walletInterface.updateWallet(
                    transaction.getSenderId(),
                    transaction.getReceiverId(),
                    transactionCreateRequest.getAmount());

            transactionStatus = responseEntity.getStatusCode().is2xxSuccessful()
                    ? TransactionStatus.SUCCESSFUL
                    : TransactionStatus.FAILURE;
        } catch (FeignException e) {
            log.warn("Wallet update failed for transaction {}: status {}",
                    transaction.getExternalTransactionId(), e.status());
            transactionStatus = TransactionStatus.FAILURE;
        }

        transactionDao.updateTransaction(transactionStatus, transaction.getExternalTransactionId());

        JSONObject jsonObject = new JSONObject();
        jsonObject.put("transactionId", transaction.getExternalTransactionId());
        jsonObject.put("transactionStatus", transactionStatus.name());
        jsonObject.put("amount", transaction.getAmount());
        jsonObject.put("senderEmail", userDirectory.findEmail(transaction.getSenderId()));
        jsonObject.put("receiverEmail", userDirectory.findEmail(transaction.getReceiverId()));

        this.kafkaTemplate.send("transaction_completed", objectMapper.writeValueAsString(jsonObject));
        return transaction.getExternalTransactionId();
    }
}
