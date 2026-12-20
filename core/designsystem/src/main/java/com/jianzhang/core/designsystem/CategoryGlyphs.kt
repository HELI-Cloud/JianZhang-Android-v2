package com.jianzhang.core.designsystem
import androidx.compose.material.icons.automirrored.filled.MenuBook

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WineBar
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryGlyph(val key: String, val label: String, val image: ImageVector, val tone: CategoryTone)

/** Stable keys are shared with legacy Android and desktop backups. */
val categoryGlyphs: List<CategoryGlyph> by lazy {
    listOf(
        CategoryGlyph("utensils", "餐饮", Icons.Filled.Restaurant, CategoryTone.Orange),
        CategoryGlyph("coffee", "咖啡", Icons.Filled.Coffee, CategoryTone.Blue),
        CategoryGlyph("pizza", "快餐", Icons.Filled.LocalPizza, CategoryTone.Orange),
        CategoryGlyph("wine", "酒饮", Icons.Filled.WineBar, CategoryTone.Violet),
        CategoryGlyph("cake", "甜品", Icons.Filled.Cake, CategoryTone.Rose),
        CategoryGlyph("car", "驾车", Icons.Filled.DirectionsCar, CategoryTone.Blue),
        CategoryGlyph("bus", "公交", Icons.Filled.DirectionsBus, CategoryTone.Violet),
        CategoryGlyph("plane", "旅行", Icons.Filled.Flight, CategoryTone.Blue),
        CategoryGlyph("shopping-bag", "购物", Icons.Filled.ShoppingBag, CategoryTone.Rose),
        CategoryGlyph("shopping-cart", "超市", Icons.Filled.ShoppingCart, CategoryTone.Rose),
        CategoryGlyph("credit-card", "银行卡", Icons.Filled.CreditCard, CategoryTone.Slate),
        CategoryGlyph("shirt", "服饰", Icons.Filled.Checkroom, CategoryTone.Rose),
        CategoryGlyph("home", "居住", Icons.Filled.Home, CategoryTone.Teal),
        CategoryGlyph("gamepad-2", "游戏", Icons.Filled.SportsEsports, CategoryTone.Violet),
        CategoryGlyph("film", "电影", Icons.Filled.Movie, CategoryTone.Violet),
        CategoryGlyph("music", "音乐", Icons.Filled.MusicNote, CategoryTone.Violet),
        CategoryGlyph("book", "书籍", Icons.AutoMirrored.Filled.MenuBook, CategoryTone.Teal),
        CategoryGlyph("graduation-cap", "教育", Icons.Filled.School, CategoryTone.Green),
        CategoryGlyph("heart-pulse", "医疗", Icons.Filled.LocalHospital, CategoryTone.Red),
        CategoryGlyph("stethoscope", "诊疗", Icons.Filled.MedicalServices, CategoryTone.Red),
        CategoryGlyph("dumbbell", "健身", Icons.Filled.FitnessCenter, CategoryTone.Green),
        CategoryGlyph("gift", "礼物", Icons.Filled.CardGiftcard, CategoryTone.Gold),
        CategoryGlyph("briefcase", "工资", Icons.Filled.Work, CategoryTone.Green),
        CategoryGlyph("medal", "奖金", Icons.Filled.EmojiEvents, CategoryTone.Gold),
        CategoryGlyph("trending-up", "理财", Icons.AutoMirrored.Outlined.TrendingUp, CategoryTone.Green),
        CategoryGlyph("laptop", "兼职", Icons.Filled.Laptop, CategoryTone.Teal),
        CategoryGlyph("piggy-bank", "储蓄", Icons.Filled.Savings, CategoryTone.Green),
        CategoryGlyph("coins", "现金", Icons.Filled.Payments, CategoryTone.Gold),
        CategoryGlyph("banknote", "钱款", Icons.Filled.AccountBalanceWallet, CategoryTone.Gold),
        CategoryGlyph("rocket", "项目", Icons.Filled.RocketLaunch, CategoryTone.Violet),
        CategoryGlyph("heart", "关爱", Icons.Filled.FavoriteBorder, CategoryTone.Rose),
        CategoryGlyph("zap", "能源", Icons.Filled.Bolt, CategoryTone.Gold),
        CategoryGlyph("umbrella", "休闲", Icons.Filled.BeachAccess, CategoryTone.Violet),
        CategoryGlyph("phone", "电话", Icons.Filled.Phone, CategoryTone.Teal),
        CategoryGlyph("wifi", "网络", Icons.Filled.Wifi, CategoryTone.Teal),
        CategoryGlyph("wallet", "钱包", Icons.Filled.Wallet, CategoryTone.Slate),
        CategoryGlyph("bank", "银行", Icons.Filled.AccountBalance, CategoryTone.Blue),
        CategoryGlyph("more-horizontal", "其他", Icons.Filled.MoreHoriz, CategoryTone.Slate),
    )
}

private val categoryGlyphsByKey by lazy { categoryGlyphs.associateBy { it.key } }

fun categoryGlyph(key: String?): CategoryGlyph = categoryGlyphsByKey[key] ?: categoryGlyphs.last()
