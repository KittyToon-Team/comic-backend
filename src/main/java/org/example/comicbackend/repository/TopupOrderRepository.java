package org.example.comicbackend.repository;

import org.example.comicbackend.entity.TopupOrder;
import org.example.comicbackend.entity.TopupOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TopupOrderRepository extends JpaRepository<TopupOrder, Integer> {

    Optional<TopupOrder> findByIdAndUser_Id(Integer id, Integer userId);

    List<TopupOrder> findByUser_IdOrderByCreatedAtDesc(Integer userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE TopupOrder o SET o.status = :paidStatus, o.paidAt = :paidAt WHERE o.id = :orderId AND o.status = :pendingStatus")
    int markAsPaid(@Param("orderId") Integer orderId,
                   @Param("pendingStatus") TopupOrderStatus pendingStatus,
                   @Param("paidStatus") TopupOrderStatus paidStatus,
                   @Param("paidAt") LocalDateTime paidAt);
}
