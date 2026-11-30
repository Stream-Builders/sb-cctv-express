// Registro de falha: se o app fechar sozinho, o erro fica guardado no celular e aparece na próxima abertura, com o botão
// Copiar, para a pessoa mandar ao suporte. Nada sai do celular sem ela copiar.
package builders.stream.cctvexpress.camera

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import java.io.File

object Registro {
  private const val ARQUIVO = "ultimo-erro.txt"
  @Volatile private var instalado = false

  fun instalar(contexto: Context) {
    if (instalado) return
    instalado = true
    val app = contexto.applicationContext
    val anterior = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { linha, erro ->
      try {
        val versao = try { app.packageManager.getPackageInfo(app.packageName, 0).versionName } catch (_: Exception) { "?" }
        val texto = "CCTV Express Câmera $versao · Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL})\n" +
          "linha: ${linha.name}\n" + erro.stackTraceToString().take(12_000)
        File(app.filesDir, ARQUIVO).writeText(texto)
      } catch (_: Throwable) {}
      anterior?.uncaughtException(linha, erro)
    }
  }

  fun mostrarSeHouver(tela: Activity): AlertDialog? {
    val f = File(tela.filesDir, ARQUIVO)
    if (!f.exists()) return null
    val texto = try { f.readText() } catch (_: Exception) { "" }
    f.delete()
    if (texto.isEmpty()) return null
    return AlertDialog.Builder(tela)
      .setTitle(R.string.app_nome)
      .setMessage(texto)
      .setPositiveButton(android.R.string.copy) { _, _ ->
        (tela.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("CCTV Express", texto))
      }
      .setNegativeButton(android.R.string.ok, null)
      .show()
  }
}
