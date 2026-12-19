package scorpion.stingerlab.sn

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog

fun ComponentActivity.enableClearEdgeToEdge() {
    enableEdgeToEdge()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
    }
}

fun BottomSheetDialog.setExpandedContent(root: View) {
    setContentView(root)
    behavior.skipCollapsed = true
    behavior.state = BottomSheetBehavior.STATE_EXPANDED
}

fun Toolbar.setDrawerButton(drawer: DrawerLayout) {
    setNavigationIcon(R.drawable.ic_menu)
    setNavigationContentDescription(R.string.open_menu)
    children.filterIsInstance<ImageButton>().firstOrNull()?.let { nav ->
        nav.minimumWidth = resources.dp(48)
        nav.setPaddingRelative(resources.dp(8), nav.paddingTop, 0, nav.paddingBottom)
    }
    setNavigationOnClickListener { drawer.openDrawer(GravityCompat.START) }
}

fun Toolbar.setBackButton(activity: ComponentActivity) {
    setNavigationIcon(R.drawable.ic_arrow_back)
    setNavigationContentDescription(R.string.navigate_back)
    setNavigationOnClickListener { activity.onBackPressedDispatcher.onBackPressed() }
}

fun Toolbar.setWrappedTitle(text: String) {
    title = text
    children.filterIsInstance<TextView>().firstOrNull { it.text == text }?.apply {
        isSingleLine = false
        ellipsize = null
    }
}

fun DrawerLayout.enableBackWhileOpen(callback: OnBackPressedCallback) {
    doOnLayout { callback.isEnabled = isDrawerOpen(GravityCompat.START) }
    addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
        override fun onDrawerOpened(drawerView: View) {
            callback.isEnabled = true
        }

        override fun onDrawerClosed(drawerView: View) {
            callback.isEnabled = false
        }
    })
}

fun Activity.requestNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
    }
}
