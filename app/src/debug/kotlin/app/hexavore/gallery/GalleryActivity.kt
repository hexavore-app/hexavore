package app.hexavore.gallery

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import app.hexavore.core.designsystem.theme.edgeToEdgeFollowing
import app.hexavore.core.designsystem.theme.systemIsDark
import dagger.hilt.android.AndroidEntryPoint

/**
 * La galerie des composants, une seconde icône en `debug`, absente du binaire `release`.
 * `AppCompatActivity`, comme l'activité principale, sous `Theme.Hexavore`.
 */
@AndroidEntryPoint
class GalleryActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdgeFollowing(darkTheme = systemIsDark())
        setContent {
            GalleryRoute()
        }
    }
}
