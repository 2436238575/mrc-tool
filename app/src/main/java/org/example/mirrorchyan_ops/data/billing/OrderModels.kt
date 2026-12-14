package org.example.mirrorchyan_ops.data.billing

import com.google.gson.annotations.SerializedName

data class OrderQueryResponse(
    @SerializedName("ec") val ec: Int? = null,
    @SerializedName("code") val code: Int? = null,
    @SerializedName("msg") val msg: String? = null,
    @SerializedName("data") val data: OrderInfo? = null,
)

data class OrderInfo(
    @SerializedName("platform") val platform: String? = null,
    @SerializedName("order_id") val orderId: String? = null,
    @SerializedName("custom_order_id") val customOrderId: String? = null,
    @SerializedName("plan_id") val planId: String? = null,
    @SerializedName("buy_count") val buyCount: Int? = null,
    @SerializedName("user_id") val userId: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("expired_at") val expiredAt: String? = null,
    @SerializedName("transferred") val transferred: Int? = null,
    @SerializedName("cdk") val cdk: String? = null,
    @SerializedName("plan") val plan: PlanInfo? = null,
)

data class PlanInfo(
    @SerializedName("title") val title: String? = null,
    @SerializedName("valid_days") val validDays: Int? = null,
    @SerializedName("group") val group: String? = null,
    @SerializedName("applications") val applications: String? = null,
    @SerializedName("modules") val modules: String? = null,
    @SerializedName("cdk_number") val cdkNumber: Int? = null,
)
