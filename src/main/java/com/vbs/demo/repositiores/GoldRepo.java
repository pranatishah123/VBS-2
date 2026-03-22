package com.vbs.demo.repositiores;

import com.vbs.demo.models.GoldSovereign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GoldRepo extends JpaRepository<GoldSovereign,Integer> {

    List<GoldSovereign> findAllByUserId(int userId);

    List<GoldSovereign> findAllByStatus(String pending);
}
