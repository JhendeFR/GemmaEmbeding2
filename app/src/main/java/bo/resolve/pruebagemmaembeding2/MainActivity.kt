package bo.resolve.pruebagemmaembeding2

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import bo.resolve.pruebagemmaembeding2.ui.GalleryViewModel
import bo.resolve.pruebagemmaembeding2.ui.SmartGalleryScreen
import bo.resolve.pruebagemmaembeding2.ui.theme.PruebaGemmaEmbeding2Theme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            PruebaGemmaEmbeding2Theme {
                val vm: GalleryViewModel = viewModel()
                val permissions = remember { requiredGalleryPermissions() }
                var hasPermission by remember { mutableStateOf(hasGalleryAccess()) }

                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    val granted = hasGalleryAccess()
                    hasPermission = granted
                    if (granted) {
                        vm.refreshFolders()
                    }
                }

                LaunchedEffect(Unit) {
                    if (hasPermission) {
                        vm.refreshFolders()
                    } else {
                        launcher.launch(permissions)
                    }
                }

                SmartGalleryScreen(
                    viewModel = vm,
                    hasMediaPermission = hasPermission,
                    onRequestPermission = { launcher.launch(permissions) }
                )
            }
        }
    }

    private fun requiredGalleryPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun hasGalleryAccess(): Boolean {
        val fullRead = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }

        val partialRead = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }

        return fullRead || partialRead
    }
}
