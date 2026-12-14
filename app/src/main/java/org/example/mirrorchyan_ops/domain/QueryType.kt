package org.example.mirrorchyan_ops.domain

enum class QueryType(val paramName: String?) {
    AUTO(null),
    CDK("cdk"),
    ORDER_ID("order_id"),
}
