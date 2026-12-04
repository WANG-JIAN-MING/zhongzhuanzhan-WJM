package app.quotadeck

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

// Caller holds the configuration mutex. Retain a rotation in memory before trying disk;
// a later request for this site must flush pending writes before rotating again.
internal suspend fun persistSessionRotation(
 expected: Site,
 renewed: Site,
 state: () -> AppState,
 publish: (AppState) -> Unit,
 write: suspend (List<Site>) -> Unit,
 onFailure: (Int, String) -> Unit = { _, _ -> },
 pause: suspend (Long) -> Unit = { delay(it) }
): Site? {
 val current=state()
 val sites=renewedSites(current.sites,expected,renewed) ?: return null
 publish(current.copy(sites=sites,sessionSaveErrors=current.sessionSaveErrors+(expected.id to "续期凭据正在保存")))
 persistPendingSessions(state,publish,write,onFailure,pause)
 return sites.first { it.id==expected.id }
}

internal suspend fun persistPendingSessions(
 state: () -> AppState,
 publish: (AppState) -> Unit,
 write: suspend (List<Site>) -> Unit,
 onFailure: (Int, String) -> Unit = { _, _ -> },
 pause: suspend (Long) -> Unit = { delay(it) }
): Boolean {
 if(state().sessionSaveErrors.isEmpty()) return true
 val sites=state().sites
 val waits=listOf(400L,1200L)
 for(attempt in 0..waits.size) {
  try {
   write(sites)
   publish(state().copy(sessionSaveErrors=emptyMap()))
   return true
  } catch(e: CancellationException) { throw e
  } catch(e: Exception) {
   val code=storageDiagnostic(e)
   onFailure(attempt+1,code)
   if(attempt==waits.size) {
    val current=state()
    publish(current.copy(sessionSaveErrors=current.sessionSaveErrors.mapValues {
     "续期凭据暂未保存，新凭据已在本次运行中保留；请勿关闭应用，点击重试保存。诊断：$code"
    }))
    return false
   }
  }
  pause(waits[attempt])
 }
 error("Unreachable")
}
