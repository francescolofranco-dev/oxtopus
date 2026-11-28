package dev.lofrancolabs.oxtopus.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Exact light palette from ShareMigo HTML template
val LightPrimary = Color(0xFF22754A)
val LightMint = Color(0xFFE2F3E8)
val LightMintBorder = Color(0xFFD6EADC)
val LightMintDivider = Color(0xFFC8E1D1)
val LightBg = Color(0xFFF5F8F6)
val LightInk = Color(0xFF18392B)
val LightMuted = Color(0xFF667B70)
val LightDebt = Color(0xFFB65336)
val LightLine = Color(0xFFE3EBE5)
val LightWhite = Color(0xFFFFFFFF)
val LightAvatarBg = Color(0xFFF1E5D7)
val LightAvatarFg = Color(0xFF815A39)
val LightSandBg = Color(0xFFF5EBDB)
val LightSandFg = Color(0xFF946835)
val LightLilacBg = Color(0xFFECE8F5)
val LightLilacFg = Color(0xFF7965A0)
val LightSkyBg = Color(0xFFE4EFF7)
val LightSkyFg = Color(0xFF3B6E94)
val LightCoralBg = Color(0xFFF9E6E1)
val LightCoralFg = Color(0xFFB65336)

// Harmonious Dark Forest Mint palette
val DarkPrimary = Color(0xFF56C288)
val DarkMint = Color(0xFF1A3427)
val DarkMintBorder = Color(0xFF274A38)
val DarkMintDivider = Color(0xFF2E5843)
val DarkBg = Color(0xFF0F1914)
val DarkInk = Color(0xFFE8F1EC)
val DarkMuted = Color(0xFF96ADA1)
val DarkDebt = Color(0xFFE58668)
val DarkLine = Color(0xFF22332A)
val DarkSurface = Color(0xFF16231C)
val DarkAvatarBg = Color(0xFF3B2F24)
val DarkAvatarFg = Color(0xFFE3C2A3)
val DarkSandBg = Color(0xFF342A1E)
val DarkSandFg = Color(0xFFE0B889)
val DarkLilacBg = Color(0xFF29243A)
val DarkLilacFg = Color(0xFFBDB0DF)
val DarkSkyBg = Color(0xFF1D2D3A)
val DarkSkyFg = Color(0xFF8EC2E6)
val DarkCoralBg = Color(0xFF3B231D)
val DarkCoralFg = Color(0xFFE58668)

@Immutable
data class ShareMigoColors(
    val primary: Color,
    val onPrimary: Color,
    val mint: Color,
    val mintBorder: Color,
    val mintDivider: Color,
    val bg: Color,
    val ink: Color,
    val muted: Color,
    val debt: Color,
    val line: Color,
    val card: Color,
    val avatarBg: Color,
    val avatarFg: Color,
    val sandBg: Color,
    val sandFg: Color,
    val lilacBg: Color,
    val lilacFg: Color,
    val skyBg: Color,
    val skyFg: Color,
    val coralBg: Color,
    val coralFg: Color,
    val isDark: Boolean
)

val LightShareMigoColors = ShareMigoColors(
    primary = LightPrimary,
    onPrimary = LightWhite,
    mint = LightMint,
    mintBorder = LightMintBorder,
    mintDivider = LightMintDivider,
    bg = LightBg,
    ink = LightInk,
    muted = LightMuted,
    debt = LightDebt,
    line = LightLine,
    card = LightWhite,
    avatarBg = LightAvatarBg,
    avatarFg = LightAvatarFg,
    sandBg = LightSandBg,
    sandFg = LightSandFg,
    lilacBg = LightLilacBg,
    lilacFg = LightLilacFg,
    skyBg = LightSkyBg,
    skyFg = LightSkyFg,
    coralBg = LightCoralBg,
    coralFg = LightCoralFg,
    isDark = false
)

val DarkShareMigoColors = ShareMigoColors(
    primary = DarkPrimary,
    onPrimary = Color(0xFF0A2417),
    mint = DarkMint,
    mintBorder = DarkMintBorder,
    mintDivider = DarkMintDivider,
    bg = DarkBg,
    ink = DarkInk,
    muted = DarkMuted,
    debt = DarkDebt,
    line = DarkLine,
    card = DarkSurface,
    avatarBg = DarkAvatarBg,
    avatarFg = DarkAvatarFg,
    sandBg = DarkSandBg,
    sandFg = DarkSandFg,
    lilacBg = DarkLilacBg,
    lilacFg = DarkLilacFg,
    skyBg = DarkSkyBg,
    skyFg = DarkSkyFg,
    coralBg = DarkCoralBg,
    coralFg = DarkCoralFg,
    isDark = true
)

val LocalShareMigoColors = staticCompositionLocalOf { LightShareMigoColors }
