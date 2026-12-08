package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contactless
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.Token
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector

fun vynceIcon(name: String, filled: Boolean = false): ImageVector {
    return when (name) {
        "home" -> if (filled) Icons.Filled.Home else Icons.Outlined.Home
        "account_balance_wallet" -> if (filled) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
        "bar_chart" -> Icons.Outlined.BarChart
        "receipt_long" -> if (filled) Icons.AutoMirrored.Filled.ReceiptLong else Icons.AutoMirrored.Outlined.ReceiptLong
        "savings" -> if (filled) Icons.Filled.Savings else Icons.Outlined.Savings
        "subscriptions" -> if (filled) Icons.Filled.Subscriptions else Icons.Outlined.Subscriptions
        "settings" -> if (filled) Icons.Filled.Settings else Icons.Outlined.Settings
        "notifications" -> Icons.Outlined.Notifications
        "notifications_active" -> Icons.Outlined.NotificationsActive
        "trending_up" -> Icons.AutoMirrored.Outlined.TrendingUp
        "arrow_downward" -> Icons.Outlined.ArrowDownward
        "arrow_upward" -> Icons.Outlined.ArrowUpward
        "arrow_outward" -> Icons.Outlined.ArrowOutward
        "swap_horiz" -> Icons.Outlined.SwapHoriz
        "flame" -> if (filled) Icons.Filled.LocalFireDepartment else Icons.Outlined.LocalFireDepartment
        "flip" -> Icons.Outlined.Flip
        "drag_handle" -> Icons.Outlined.DragHandle
        "lock" -> Icons.Outlined.Lock
        "backspace" -> Icons.AutoMirrored.Outlined.Backspace
        "key" -> Icons.Outlined.Key
        "verified_user" -> Icons.Outlined.VerifiedUser
        "shopping_bag" -> Icons.Outlined.ShoppingBag
        "account_balance" -> Icons.Outlined.AccountBalance
        "local_cafe" -> Icons.Outlined.LocalCafe
        "train" -> Icons.Outlined.Train
        "credit_card" -> Icons.Outlined.CreditCard
        "contactless" -> Icons.Outlined.Contactless
        "nfc" -> Icons.Outlined.Nfc
        "show_chart" -> Icons.AutoMirrored.Outlined.ShowChart
        "token" -> Icons.Outlined.Token
        "shield" -> Icons.Outlined.Shield
        "flight_takeoff" -> Icons.Outlined.FlightTakeoff
        "home_work" -> Icons.Outlined.HomeWork
        "laptop_mac" -> Icons.Outlined.LaptopMac
        "school" -> Icons.Outlined.School
        "directions_car" -> Icons.Outlined.DirectionsCar
        "autorenew" -> Icons.Outlined.Autorenew
        "lightbulb" -> Icons.Outlined.Lightbulb
        "person" -> Icons.Outlined.Person
        "currency_exchange" -> Icons.Outlined.CurrencyExchange
        "insights" -> Icons.Outlined.Insights
        "event_repeat" -> Icons.Outlined.EventRepeat
        "visibility" -> Icons.Outlined.Visibility
        "visibility_off" -> Icons.Outlined.VisibilityOff
        "shield_lock" -> Icons.Outlined.Security
        "palette" -> Icons.Outlined.Palette
        "vibration" -> Icons.Outlined.Vibration
        "dark_mode" -> Icons.Outlined.DarkMode
        "light_mode" -> Icons.Outlined.LightMode
        "add" -> Icons.Outlined.Add
        "close" -> Icons.Outlined.Close
        "chevron_right" -> Icons.Outlined.ChevronRight
        "check" -> Icons.Outlined.Check
        "check_circle" -> if (filled) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle
        "expand_more" -> Icons.Outlined.ExpandMore
        "expand_less" -> Icons.Outlined.ExpandLess
        "arrow_back" -> Icons.AutoMirrored.Outlined.ArrowBack
        "system_update" -> Icons.Outlined.SystemUpdate
        "table_view" -> Icons.Outlined.TableView
        "open_in_new" -> Icons.AutoMirrored.Outlined.OpenInNew
        "error_outline" -> Icons.Outlined.ErrorOutline
        "photo_camera" -> Icons.Outlined.PhotoCamera
        "image" -> Icons.Outlined.Image
        "download" -> Icons.Outlined.Download
        "upload_file" -> Icons.Outlined.UploadFile
        "payments" -> Icons.Outlined.Payments
        "label" -> Icons.AutoMirrored.Outlined.Label
        "category" -> Icons.Outlined.Category
        "delete_outline" -> Icons.Outlined.DeleteOutline
        "edit" -> Icons.Outlined.Edit
        "refresh" -> Icons.Outlined.Refresh
        else -> Icons.Outlined.AccountBalanceWallet
    }
}
