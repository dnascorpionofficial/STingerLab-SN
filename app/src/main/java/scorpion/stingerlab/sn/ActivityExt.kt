package scorpion.stingerlab.sn

import android.os.Build
import android.view.View
import android.widget.ImageButton
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.core.view.children
import androidx.core.view.doOnLayout
import androidx.drawerlayout.widget.DrawerLayout

fun ComponentActivity.enableClearEdgeToEdge() {
    enableEdgeToEdge()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
    }
}

fun Toolbar.setDrawerButton(drawer: DrawerLayout) {
    setNavigationIcon(R.drawable.ic_menu)
    setNavigationContentDescription(R.string.open_menu)
    children.filterIsInstance<ImageButton>().firstOrNull()?.let { nav ->
        val d = resources.displayMetrics.density
        nav.minimumWidth = (48 * d).toInt()
        nav.setPaddingRelative((8 * d).toInt(), nav.paddingTop, 0, nav.paddingBottom)
    }
    setNavigationOnClickListener { drawer.openDrawer(GravityCompat.START) }
}

fun Toolbar.setBackButton(activity: ComponentActivity) {
    setNavigationIcon(R.drawable.ic_arrow_back)
    setNavigationContentDescription(R.string.navigate_back)
    setNavigationOnClickListener { activity.onBackPressedDispatcher.onBackPressed() }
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
