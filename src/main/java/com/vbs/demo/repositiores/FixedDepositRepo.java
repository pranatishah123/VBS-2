package com.vbs.demo.repositiores;

import com.vbs.demo.models.FixedDeposit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FixedDepositRepo extends JpaRepository<FixedDeposit,Integer> {

    List<FixedDeposit> findAllByUserId(int userId);

    List<FixedDeposit> findAllByStatus(String pending);
}
