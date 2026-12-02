package app.quotadeck

import java.net.URI

// Only open the configured HTTPS site; never include saved credentials in the link.
internal fun accountTopUpUrl(site: Site): String? {
 if(!site.account || site.subscription) return null
 return runCatching {
  val base=URI(site.url)
  require(base.scheme.equals("https",ignoreCase=true) && base.host!=null && base.rawUserInfo==null && base.rawQuery==null && base.rawFragment==null)
  val path=base.rawPath.trimEnd('/')
  val route=if(path.endsWith("/console/topup")) path else path+"/console/topup"
  URI("https://${base.rawAuthority}$route").toASCIIString()
 }.getOrNull()
}
