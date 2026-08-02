package com.bitirmeprojesi.universitynet.domain.model

/**
 * UI'nin kullandığı SADE kullanıcı modeli (UserDto'dan eşlenir).
 * Neden ayrı: DTO ağ şekli; bunu UI'ya sızdırmayız. Ağ değişse UI etkilenmesin diye
 * repository DTO → User çevirir. created_at/updated_at gibi UI'nın işine yaramayan alanları almadık.
 */
data class User(
    val id: String,
    val email: String,
    val role: String,
    val fullName: String,
    val avatarMediaId: String?,
    val isBlocked: Boolean,
)
