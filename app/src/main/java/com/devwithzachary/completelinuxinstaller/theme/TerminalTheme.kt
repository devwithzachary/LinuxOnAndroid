package com.devwithzachary.completelinuxinstaller.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class TerminalTheme(
    val id: String,
    val name: String,
    val defaultFg: Color,
    val defaultBg: Color,
    val cursorColor: Color,
    val selectionColor: Color,
    val ansiColors: List<Color>,
    val isCustom: Boolean = false
) {
    companion object {
        val LINUX_ON_ANDROID = TerminalTheme(
            id = "linux_on_android",
            name = "LinuxOnAndroid",
            defaultFg = Color(0xFFE1E4D9),
            defaultBg = Color(0xFF11140E),
            cursorColor = Color(0xFFB1D17A),
            selectionColor = Color(0xFF334E09),
            ansiColors = listOf(
                Color(0xFF1D211A), Color(0xFFF07167), Color(0xFFB1D17A), Color(0xFFF2BC6E),
                Color(0xFF7FB3D5), Color(0xFFD896C8), Color(0xFF76C7B7), Color(0xFFE1E4D9),
                Color(0xFF8E9285), Color(0xFFFFB4AB), Color(0xFFCDEDA3), Color(0xFFFFDDB3),
                Color(0xFFA3CFEB), Color(0xFFEBB4DE), Color(0xFF9CE0D2), Color(0xFFF8FAF2)
            )
        )

        val DRACULA = TerminalTheme(
            id = "dracula",
            name = "Dracula",
            defaultFg = Color(0xFFF8F8F2),
            defaultBg = Color(0xFF282A36),
            cursorColor = Color(0xFFF8F8F2),
            selectionColor = Color(0xFF44475A),
            ansiColors = listOf(
                Color(0xFF21222C), Color(0xFFFF5555), Color(0xFF50FA7B), Color(0xFFF1FA8C),
                Color(0xFFBD93F9), Color(0xFFFF79C6), Color(0xFF8BE9FD), Color(0xFFF8F8F2),
                Color(0xFF6272A4), Color(0xFFFF6E6E), Color(0xFF69FF94), Color(0xFFFFFFA5),
                Color(0xFFD6ACFF), Color(0xFFFF92D0), Color(0xFFA4FFFF), Color(0xFFFFFFFF)
            )
        )

        val SOLARIZED_DARK = TerminalTheme(
            id = "solarized_dark",
            name = "Solarized Dark",
            defaultFg = Color(0xFF839496),
            defaultBg = Color(0xFF002B36),
            cursorColor = Color(0xFF839496),
            selectionColor = Color(0xFF073642),
            ansiColors = listOf(
                Color(0xFF073642), Color(0xFFDC322F), Color(0xFF859900), Color(0xFFB58900),
                Color(0xFF268BD2), Color(0xFFD33682), Color(0xFF2AA198), Color(0xFFEEE8D5),
                Color(0xFF002B36), Color(0xFFCB4B16), Color(0xFF586E75), Color(0xFF657B83),
                Color(0xFF839496), Color(0xFF6C71C4), Color(0xFF93A1A1), Color(0xFFFDF6E3)
            )
        )

        val MONOKAI = TerminalTheme(
            id = "monokai",
            name = "Monokai",
            defaultFg = Color(0xFFF8F8F2),
            defaultBg = Color(0xFF272822),
            cursorColor = Color(0xFFF8F8F0),
            selectionColor = Color(0xFF49483E),
            ansiColors = listOf(
                Color(0xFF272822), Color(0xFFF92672), Color(0xFFA6E22E), Color(0xFFE6DB74),
                Color(0xFF66D9EF), Color(0xFFAE81FF), Color(0xFFA1EFE4), Color(0xFFF8F8F2),
                Color(0xFF75715E), Color(0xFFFD5FF1), Color(0xFFA6E22E), Color(0xFFE6DB74),
                Color(0xFF66D9EF), Color(0xFFAE81FF), Color(0xFFA1EFE4), Color(0xFFF8F8F2)
            )
        )

        val ONE_DARK = TerminalTheme(
            id = "one_dark",
            name = "One Dark",
            defaultFg = Color(0xFFABB2BF),
            defaultBg = Color(0xFF282C34),
            cursorColor = Color(0xFF528BFF),
            selectionColor = Color(0xFF3E4451),
            ansiColors = listOf(
                Color(0xFF282C34), Color(0xFFE06C75), Color(0xFF98C379), Color(0xFFE5C07B),
                Color(0xFF61AFEF), Color(0xFFC678DD), Color(0xFF56B6C2), Color(0xFFABB2BF),
                Color(0xFF5C6370), Color(0xFFE06C75), Color(0xFF98C379), Color(0xFFE5C07B),
                Color(0xFF61AFEF), Color(0xFFC678DD), Color(0xFF56B6C2), Color(0xFFFFFFFF)
            )
        )

        val CYBERPUNK = TerminalTheme(
            id = "cyberpunk",
            name = "Cyberpunk",
            defaultFg = Color(0xFF00FF9F),
            defaultBg = Color(0xFF0D0221),
            cursorColor = Color(0xFFFF0055),
            selectionColor = Color(0xFF3A0066),
            ansiColors = listOf(
                Color(0xFF0D0221), Color(0xFFFF0055), Color(0xFF00FF9F), Color(0xFFFFE600),
                Color(0xFF00B8FF), Color(0xFFD900FF), Color(0xFF00F0FF), Color(0xFFE2E2E2),
                Color(0xFF2A085C), Color(0xFFFF3377), Color(0xFF33FFAF), Color(0xFFFFEB33),
                Color(0xFF33C6FF), Color(0xFFE033FF), Color(0xFF33F3FF), Color(0xFFFFFFFF)
            )
        )

        val CATPPUCCIN_MOCHA = TerminalTheme(
            id = "catppuccin_mocha",
            name = "Catppuccin Mocha",
            defaultFg = Color(0xFFCDD6F4),
            defaultBg = Color(0xFF1E1E2E),
            cursorColor = Color(0xFFF5E0DC),
            selectionColor = Color(0xFF585B70),
            ansiColors = listOf(
                Color(0xFF45475A), Color(0xFFF38BA8), Color(0xFFA6E3A1), Color(0xFFF9E2AF),
                Color(0xFF89B4FA), Color(0xFFF5C2E7), Color(0xFF94E2D5), Color(0xFFBAC2DE),
                Color(0xFF585B70), Color(0xFFF38BA8), Color(0xFFA6E3A1), Color(0xFFF9E2AF),
                Color(0xFF89B4FA), Color(0xFFF5C2E7), Color(0xFF94E2D5), Color(0xFFA6ADC8)
            )
        )

        val CATPPUCCIN_LATTE = TerminalTheme(
            id = "catppuccin_latte",
            name = "Catppuccin Latte",
            defaultFg = Color(0xFF4C4F69),
            defaultBg = Color(0xFFEFF1F5),
            cursorColor = Color(0xFFDC8A78),
            selectionColor = Color(0xFFACB0BE),
            ansiColors = listOf(
                Color(0xFF5C5F77), Color(0xFFD20F39), Color(0xFF40A02B), Color(0xFFDF8E1D),
                Color(0xFF1E66F5), Color(0xFFEA76CB), Color(0xFF179299), Color(0xFFACB0BE),
                Color(0xFF6C6F85), Color(0xFFD20F39), Color(0xFF40A02B), Color(0xFFDF8E1D),
                Color(0xFF1E66F5), Color(0xFFEA76CB), Color(0xFF179299), Color(0xFFBCC0CC)
            )
        )

        val TOKYO_NIGHT = TerminalTheme(
            id = "tokyo_night",
            name = "Tokyo Night",
            defaultFg = Color(0xFFC0CAF5),
            defaultBg = Color(0xFF1A1B26),
            cursorColor = Color(0xFFC0CAF5),
            selectionColor = Color(0xFF33467C),
            ansiColors = listOf(
                Color(0xFF15161E), Color(0xFFF7768E), Color(0xFF9ECE6A), Color(0xFFE0AF68),
                Color(0xFF7AA2F7), Color(0xFFBB9AF7), Color(0xFF7DCFFF), Color(0xFFA9B1D6),
                Color(0xFF414868), Color(0xFFF7768E), Color(0xFF9ECE6A), Color(0xFFE0AF68),
                Color(0xFF7AA2F7), Color(0xFFBB9AF7), Color(0xFF7DCFFF), Color(0xFFC0CAF5)
            )
        )

        val GRUVBOX_DARK = TerminalTheme(
            id = "gruvbox_dark",
            name = "Gruvbox Dark",
            defaultFg = Color(0xFFEBDBB2),
            defaultBg = Color(0xFF282828),
            cursorColor = Color(0xFFEBDBB2),
            selectionColor = Color(0xFF504945),
            ansiColors = listOf(
                Color(0xFF282828), Color(0xFFCC241D), Color(0xFF98971A), Color(0xFFD79921),
                Color(0xFF458588), Color(0xFFB16286), Color(0xFF689D6A), Color(0xFFA89984),
                Color(0xFF928374), Color(0xFFFB4934), Color(0xFFB8BB26), Color(0xFFFABD2F),
                Color(0xFF83A598), Color(0xFFD3869B), Color(0xFF8EC07C), Color(0xFFEBDBB2)
            )
        )

        val GRUVBOX_LIGHT = TerminalTheme(
            id = "gruvbox_light",
            name = "Gruvbox Light",
            defaultFg = Color(0xFF3C3836),
            defaultBg = Color(0xFFFBF1C7),
            cursorColor = Color(0xFF3C3836),
            selectionColor = Color(0xFFD5C4A1),
            ansiColors = listOf(
                Color(0xFFFBF1C7), Color(0xFFCC241D), Color(0xFF98971A), Color(0xFFD79921),
                Color(0xFF458588), Color(0xFFB16286), Color(0xFF689D6A), Color(0xFF7C6F64),
                Color(0xFF928374), Color(0xFF9D0006), Color(0xFF79740E), Color(0xFFB57614),
                Color(0xFF076678), Color(0xFF8F3F71), Color(0xFF427B58), Color(0xFF3C3836)
            )
        )

        val NORD = TerminalTheme(
            id = "nord",
            name = "Nord",
            defaultFg = Color(0xFFD8DEE9),
            defaultBg = Color(0xFF2E3440),
            cursorColor = Color(0xFFD8DEE9),
            selectionColor = Color(0xFF434C5E),
            ansiColors = listOf(
                Color(0xFF3B4252), Color(0xFFBF616A), Color(0xFFA3BE8C), Color(0xFFEBCB8B),
                Color(0xFF81A1C1), Color(0xFFB48EAD), Color(0xFF88C0D0), Color(0xFFE5E9F0),
                Color(0xFF4C566A), Color(0xFFBF616A), Color(0xFFA3BE8C), Color(0xFFEBCB8B),
                Color(0xFF81A1C1), Color(0xFFB48EAD), Color(0xFF8FBCBB), Color(0xFFECEFF4)
            )
        )

        val SOLARIZED_LIGHT = TerminalTheme(
            id = "solarized_light",
            name = "Solarized Light",
            defaultFg = Color(0xFF657B83),
            defaultBg = Color(0xFFFDF6E3),
            cursorColor = Color(0xFF657B83),
            selectionColor = Color(0xFFEEE8D5),
            ansiColors = listOf(
                Color(0xFF073642), Color(0xFFDC322F), Color(0xFF859900), Color(0xFFB58900),
                Color(0xFF268BD2), Color(0xFFD33682), Color(0xFF2AA198), Color(0xFFEEE8D5),
                Color(0xFF002B36), Color(0xFFCB4B16), Color(0xFF586E75), Color(0xFF657B83),
                Color(0xFF839496), Color(0xFF6C71C4), Color(0xFF93A1A1), Color(0xFFFDF6E3)
            )
        )

        val ROSE_PINE = TerminalTheme(
            id = "rose_pine",
            name = "Rose Pine",
            defaultFg = Color(0xFFE0DEF4),
            defaultBg = Color(0xFF191724),
            cursorColor = Color(0xFF524F67),
            selectionColor = Color(0xFF403D52),
            ansiColors = listOf(
                Color(0xFF26233A), Color(0xFFEB6F92), Color(0xFF31748F), Color(0xFFF6C177),
                Color(0xFF9CCFD8), Color(0xFFC4A7E7), Color(0xFFEBBCBA), Color(0xFFE0DEF4),
                Color(0xFF6E6A86), Color(0xFFEB6F92), Color(0xFF31748F), Color(0xFFF6C177),
                Color(0xFF9CCFD8), Color(0xFFC4A7E7), Color(0xFFEBBCBA), Color(0xFFE0DEF4)
            )
        )

        val KANAGAWA = TerminalTheme(
            id = "kanagawa",
            name = "Kanagawa",
            defaultFg = Color(0xFFDCD7BA),
            defaultBg = Color(0xFF1F1F28),
            cursorColor = Color(0xFFC8C093),
            selectionColor = Color(0xFF2D4F67),
            ansiColors = listOf(
                Color(0xFF090618), Color(0xFFC34043), Color(0xFF76946A), Color(0xFFC0A36E),
                Color(0xFF7E9CD8), Color(0xFF957FB8), Color(0xFF6A9589), Color(0xFFC8C093),
                Color(0xFF727169), Color(0xFFE82424), Color(0xFF98BB6C), Color(0xFFE6C384),
                Color(0xFF7FB4CA), Color(0xFF938AA9), Color(0xFF7AA89F), Color(0xFFDCD7BA)
            )
        )

        val EVERFOREST_DARK = TerminalTheme(
            id = "everforest_dark",
            name = "Everforest Dark",
            defaultFg = Color(0xFFD3C6AA),
            defaultBg = Color(0xFF2D353B),
            cursorColor = Color(0xFFD3C6AA),
            selectionColor = Color(0xFF543A48),
            ansiColors = listOf(
                Color(0xFF475258), Color(0xFFE67E80), Color(0xFFA7C080), Color(0xFFDBBC7F),
                Color(0xFF7FBBB3), Color(0xFFD699B6), Color(0xFF83C092), Color(0xFFD3C6AA),
                Color(0xFF475258), Color(0xFFE67E80), Color(0xFFA7C080), Color(0xFFDBBC7F),
                Color(0xFF7FBBB3), Color(0xFFD699B6), Color(0xFF83C092), Color(0xFFD3C6AA)
            )
        )

        val DEFAULT = LINUX_ON_ANDROID

        val PRESETS = listOf(
            LINUX_ON_ANDROID,
            DRACULA,
            CATPPUCCIN_MOCHA,
            CATPPUCCIN_LATTE,
            TOKYO_NIGHT,
            GRUVBOX_DARK,
            GRUVBOX_LIGHT,
            NORD,
            SOLARIZED_DARK,
            SOLARIZED_LIGHT,
            ONE_DARK,
            MONOKAI,
            ROSE_PINE,
            KANAGAWA,
            EVERFOREST_DARK,
            CYBERPUNK
        )

        fun getById(id: String): TerminalTheme {
            return PRESETS.firstOrNull { it.id == id } ?: DEFAULT
        }

        fun colorToHex(color: Color): String {
            val argb = color.toArgb()
            return String.format("#%08X", argb)
        }

        fun colorToRgbHex(color: Color): String {
            val argb = color.toArgb()
            val alpha = (argb ushr 24) and 0xFF
            return if (alpha == 0xFF) {
                String.format("#%06X", argb and 0xFFFFFF)
            } else {
                String.format("#%08X", argb)
            }
        }

        fun hexToColor(hex: String, fallback: Color = Color.White): Color {
            return try {
                val cleanHex = hex.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
                val colorInt = when (cleanHex.length) {
                    6 -> (0xFF000000.toInt() or cleanHex.toLong(16).toInt())
                    8 -> cleanHex.toLong(16).toInt()
                    else -> fallback.toArgb()
                }
                Color(colorInt)
            } catch (_: Exception) {
                fallback
            }
        }
    }
}
