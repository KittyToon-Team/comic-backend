package org.example.comicbackend.repository;

import org.example.comicbackend.entity.PointTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PointTransactionRepository extends JpaRepository<PointTransaction, Integer> {

    List<PointTransaction> findByUser_IdOrderByCreatedAtDesc(Integer userId);

    boolean existsByRef(String ref);
}
