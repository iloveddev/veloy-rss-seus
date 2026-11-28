package kg.fs.veylo.rss.data.remote.oauth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OAuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Long = 3600L,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("id_token") val idToken: String? = null,
    @SerialName("scope") val scope: String? = null
)

@Serializable
data class OAuthErrorResponse(
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null
)

@Serializable
data class OidcUserInfoDto(
    val sub: String,
    val name: String? = null,
    @SerialName("preferred_username") val preferredUsername: String? = null,
    val picture: String? = null,
    val profile: String? = null,
    val bio: String? = null,
    val website: String? = null,
    val locale: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)
