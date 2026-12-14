package com.mrctool.domain

enum class QueryType(val paramName: String?) {
    AUTO(null),
    CDK("cdk"),
    ORDER_ID("order_id"),
}
