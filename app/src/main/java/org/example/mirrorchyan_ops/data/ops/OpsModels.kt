package org.example.mirrorchyan_ops.data.ops

import com.google.gson.annotations.SerializedName

data class TokenPair(
    @SerializedName("access_token") val accessToken: String? = null,
    @SerializedName("refresh_token") val refreshToken: String? = null,
)

data class MeInfo(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("display_name") val displayName: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("roles") val roles: List<String>? = null,
    @SerializedName("permissions") val permissions: List<String>? = null,
)

data class DownloadLogsData(
    @SerializedName("list") val list: List<DownloadLog>? = null,
    @SerializedName("total") val total: Int? = null,
    @SerializedName("page") val page: Int? = null,
    @SerializedName("page_size") val pageSize: Int? = null,
)

data class DownloadLog(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("cdk") val cdk: String? = null,
    @SerializedName("resource") val resource: String? = null,
    @SerializedName("ip") val ip: String? = null,
    @SerializedName("ua") val ua: String? = null,
    @SerializedName("filesize") val filesize: Long? = null,
    @SerializedName("version") val version: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
)
