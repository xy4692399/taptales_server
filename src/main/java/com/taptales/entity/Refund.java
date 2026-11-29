package com.taptales.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("refund")
public class Refund {
    @TableId(type = IdType.AUTO)
    private Long id;
    /** FK -> promo_order.id */
    private Long orderId;
    private Long userId;
    private BigDecimal amount;
    /** 0=pending approval, 1=approved (awaiting wx callback), 2=rejected, 3=refunded, 4=failed */
    private Integer status;
    private String wxTransactionId;   // original wechat transaction id
    private String wxRefundId;        // wechat refund id after callback
    private String reason;            // user-provided reason
    private String rejectReason;      // admin rejection reason
    private LocalDateTime approvedAt;
    private LocalDateTime processedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
