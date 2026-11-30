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
      // o servidor RTSP do modo câmera (biblioteca RTSP-Server) cancela a corrotina do cliente quando o computador
      // reconecta, e o cancelamento ("StandaloneCoroutine was cancelling") escapa numa linha de trabalho dele. Isso não é
      // falha da câmera: só aquela linha termina (o pool cria outra) e o servidor segue atendendo. Erro na linha da tela
      // continua fechando o app e sendo registrado.
      if (linha !== android.os.Looper.getMainLooper().thread && (cancelamento(erro) || linha.name.startsWith("DefaultDispatcher-worker"))) {
        guardar(app, linha, erro, ARQUIVO_CONTIDO)
        return@setDefaultUncaughtExceptionHandler
      }
      guardar(app, linha, erro, ARQUIVO)
      anterior?.uncaughtException(linha, erro)
    }
  }

  private const val ARQUIVO_CONTIDO = "erros-contidos.txt"

  private fun cancelamento(e: Throwable?): Boolean {
    var x = e
    var n = 0
    while (x != null && n++ < 8) { if (x is java.util.concurrent.CancellationException) return true; x = x.cause }
    return false
  }

  private fun guardar(app: Context, linha: Thread, erro: Throwable, nome: String) {
    try {
      val versao = try { app.packageManager.getPackageInfo(app.packageName, 0).versionName } catch (_: Exception) { "?" }
      val texto = "CCTV Express Câmera $versao · Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL})\n" +
        "linha: ${linha.name}\n" + erro.stackTraceToString().take(12_000)
      val f = File(app.filesDir, nome)
      // os contidos acumulam pouco (só os últimos), o que fechou o app fica sozinho
      if (nome == ARQUIVO_CONTIDO) f.writeText(((if (f.exists()) f.readText() else "") + "\n---\n" + texto).takeLast(24_000)) else f.writeText(texto)
    } catch (_: Throwable) {}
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
