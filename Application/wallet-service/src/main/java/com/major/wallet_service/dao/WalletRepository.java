package com.major.wallet_service.dao;

import com.major.wallet_service.model.Wallet;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

public interface WalletRepository extends CrudRepository<Wallet, Integer> {

    Wallet findWalletByWalletId(String walletId);

    /**
     * Atomic debit: the balance check and the update happen in one SQL statement,
     * so two concurrent payments can never overdraw the same wallet.
     * Returns the number of rows updated (0 = wallet missing or insufficient balance).
     */
    @Modifying
    @Query("update Wallet w set w.balance = w.balance - ?2 where w.walletId = ?1 and w.balance >= ?2")
    int debit(String walletId, Long amount);

    @Modifying
    @Query("update Wallet w set w.balance = w.balance + ?2 where w.walletId = ?1")
    int credit(String walletId, Long amount);

}
