package com.mrctool.domain

object QueryTypeDetector {

    private val cdkPattern = Regex("^[0-9a-fA-F]{24}$")
    private val orderPattern = Regex("^(WeN|ALN)[0-9A-Za-z]{16,}$")

    /**
     * 只在有充分把握时自动判断；返回 null 表示让用户选择。
     */
    fun detect(rawInput: String): QueryType? {
        val input = rawInput.trim()
        if (input.isEmpty()) return null
        return when {
            cdkPattern.matches(input) -> QueryType.CDK
            orderPattern.matches(input) -> QueryType.ORDER_ID
            else -> null
        }
    }

    fun resolve(rawInput: String, override: QueryType): QueryType? =
        if (override == QueryType.AUTO) detect(rawInput) else override
}
