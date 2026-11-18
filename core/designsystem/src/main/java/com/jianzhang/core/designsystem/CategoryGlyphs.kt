package com.jianzhang.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocalPizza
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryGlyph(val key: String, val label: String, val image: ImageVector)

/** Stable keys are shared with legacy Android and desktop backups. */
val categoryGlyphs: List<CategoryGlyph> by lazy {
    listOf(
        CategoryGlyph("utensils", "餐饮", Icons.Outlined.Restaurant),
        CategoryGlyph("coffee", "咖啡", Icons.Outlined.Coffee),
        CategoryGlyph("pizza", "快餐", Icons.Outlined.LocalPizza),
        CategoryGlyph("wine", "酒饮", Icons.Outlined.WineBar),
        CategoryGlyph("cake", "甜品", Icons.Outlined.Cake),
        CategoryGlyph("car", "驾车", Icons.Outlined.DirectionsCar),
        CategoryGlyph("bus", "公交", Icons.Outlined.DirectionsBus),
        CategoryGlyph("plane", "旅行", Icons.Outlined.Flight),
        CategoryGlyph("shopping-bag", "购物", Icons.Outlined.ShoppingBag),
        CategoryGlyph("shopping-cart", "超市", Icons.Outlined.ShoppingCart),
        CategoryGlyph("credit-card", "银行卡", Icons.Outlined.CreditCard),
        CategoryGlyph("shirt", "服饰", Icons.Outlined.Checkroom),
        CategoryGlyph("home", "居住", Icons.Outlined.Home),
        CategoryGlyph("gamepad-2", "游戏", Icons.Outlined.SportsEsports),
        CategoryGlyph("film", "电影", Icons.Outlined.Movie),
        CategoryGlyph("music", "音乐", Icons.Outlined.MusicNote),
        CategoryGlyph("book", "书籍", Icons.Outlined.MenuBook),
        CategoryGlyph("graduation-cap", "教育", Icons.Outlined.School),
        CategoryGlyph("heart-pulse", "医疗", Icons.Outlined.LocalHospital),
        CategoryGlyph("stethoscope", "诊疗", Icons.Outlined.MedicalServices),
        CategoryGlyph("dumbbell", "健身", Icons.Outlined.FitnessCenter),
        CategoryGlyph("gift", "礼物", Icons.Outlined.CardGiftcard),
        CategoryGlyph("briefcase", "工资", Icons.Outlined.Work),
        CategoryGlyph("medal", "奖金", Icons.Outlined.EmojiEvents),
        CategoryGlyph("trending-up", "理财", Icons.AutoMirrored.Outlined.TrendingUp),
        CategoryGlyph("laptop", "兼职", Icons.Outlined.Laptop),
        CategoryGlyph("piggy-bank", "储蓄", Icons.Outlined.Savings),
        CategoryGlyph("coins", "现金", Icons.Outlined.Payments),
        CategoryGlyph("banknote", "钱款", Icons.Outlined.AccountBalanceWallet),
        CategoryGlyph("rocket", "项目", Icons.Outlined.RocketLaunch),
        CategoryGlyph("heart", "关爱", Icons.Outlined.FavoriteBorder),
        CategoryGlyph("zap", "能源", Icons.Outlined.Bolt),
        CategoryGlyph("umbrella", "休闲", Icons.Outlined.BeachAccess),
        CategoryGlyph("phone", "电话", Icons.Outlined.Phone),
        CategoryGlyph("wifi", "网络", Icons.Outlined.Wifi),
        CategoryGlyph("wallet", "钱包", Icons.Outlined.Wallet),
        CategoryGlyph("bank", "银行", Icons.Outlined.AccountBalance),
        CategoryGlyph("more-horizontal", "其他", Icons.Outlined.MoreHoriz),
    )
}

private val categoryGlyphsByKey by lazy { categoryGlyphs.associateBy { it.key } }

fun categoryGlyph(key: String?): CategoryGlyph = categoryGlyphsByKey[key] ?: categoryGlyphs.last()
