package com.major.wallet_service.service;

import com.major.wallet_service.dao.WalletRepository;
import com.major.wallet_service.model.Wallet;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {

    private Long initialBalance = 100L;

    @Autowired
    WalletRepository walletRepository;


    /**
     * User onboarding flow
     *
     *
     */
    @KafkaListener(topics = {"user_created"}, groupId = "jbdl123")
    public void createWallet(String msg) {
        try {
            JSONObject userJsonObject = (org.json.simple.JSONObject) new JSONParser().parse(msg);

            String mobileNumber = (String) userJsonObject.get("phone");

            Wallet wallet = Wallet.builder()
                    .walletId(mobileNumber)
                    .currency("INR")
                    .balance(initialBalance)
                    .build();

            walletRepository.save(wallet);

        } catch (ParseException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Moves money between two wallets as a single database transaction.
     * If any step fails, both the debit and the credit are rolled back.
     */
    @Transactional
    public String updateWallet(String senderId, String receiverId, Long amount) {
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (senderId.equals(receiverId)) {
            throw new IllegalArgumentException("Sender and receiver must be different");
        }
        if (walletRepository.findWalletByWalletId(receiverId) == null) {
            throw new IllegalStateException("Receiver wallet not found");
        }

        int debited = walletRepository.debit(senderId, amount);
        if (debited == 0) {
            throw new IllegalStateException("Sender wallet not found or insufficient balance");
        }

        int credited = walletRepository.credit(receiverId, amount);
        if (credited == 0) {
            // Rolls back the debit above
            throw new IllegalStateException("Credit to receiver failed");
        }

        return "Wallet Updated Successfully";
    }


}
