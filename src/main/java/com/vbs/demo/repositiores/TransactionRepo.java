package com.vbs.demo.repositiores;

import com.vbs.demo.models.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionRepo extends JpaRepository<Transaction,Integer> {


    List<Transaction> findTop5ByUserIdOrderByDateDesc(int id);

    List<Transaction> findAllByUserId(int id);
}
