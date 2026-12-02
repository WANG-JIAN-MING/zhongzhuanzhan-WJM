package app.quotadeck

import org.junit.Assert.*
import org.junit.Test

class MoyuuSessionTest {
 private val site=Site(id="moyuu",name="Moyuu",url="https://moyuu.cc",key="expired",account=true,userId="7",cookie="new_api_refresh=old")
 private fun response()=SessionResponse(200,"""{"success":true,"data":{"access_token":"renewed","token_type":"Bearer","access_expires_at":4102444800,"user":{"id":7}}}""",listOf("new_api_refresh=rotated; Path=/api/user/auth; Secure; HttpOnly"))

 @Test fun exactHttpsOriginOnly() {
  listOf("https://moyuu.cc","https://MOYUU.CC/","https://moyuu.cc:443").forEach { assertTrue(it,isCookieSessionOrigin(it)) }
  listOf("http://moyuu.cc","https://moyuu.cc:444","https://moyuu.cc.evil.test","https://evil.moyuu.cc","https://user@moyuu.cc","https://moyuu.cc/path","https://moyuu.cc?x=1","https://moyuu.cc#x").forEach { assertFalse(it,isCookieSessionOrigin(it)) }
 }
 @Test fun bindingRotatesAndVerifiesRefreshCookie() {
  var calls=0
  val bound=prepareSessionBinding(site) { calls++; response() }
  assertEquals(1,calls)
  assertEquals("renewed",bound.key)
  assertEquals("new_api_refresh=rotated",bound.cookie)
  assertEquals("7",bound.userId)
  assertTrue(supportsSessionRenewal(site.copy(account=false,subscription=true)))
  assertFalse(supportsSessionRenewal(site.copy(cookie="")))
  assertFalse(supportsSessionRenewal(site.copy(account=false)))
 }
 @Test fun expiredBearerRenewsAndPersistsAcrossRestart() {
  var stored=listOf(site)
  var refreshes=0
  val session=AccountSession(site,{ target,_ ->
   if(target.key=="expired") throw QuotaHttpException(401,"未授权")
   assertEquals("new_api_refresh=rotated",target.cookie)
   "ok"
  },{ refreshes++; response() },{ stored=renewedSites(stored,site,it)!! })
  assertEquals("ok",session.read(site,"/api/user/self"))
  assertEquals(1,refreshes)
  val restarted=AccountSession(stored.single(),{ target,_ ->
   assertEquals("renewed",target.key)
   assertEquals("new_api_refresh=rotated",target.cookie)
   "ok"
  },{ error("valid saved credentials must not refresh") },{ error("unexpected rotation") })
  assertEquals("ok",restarted.read(stored.single(),"/api/user/self"))
 }
 @Test fun bindingRequiresRefreshCookieInsteadOfAcceptingOnlyShortLivedBearer() {
  try {
   prepareSessionBinding(site.copy(cookie="")) { error("must not request") }
   fail("missing refresh cookie must fail binding")
  } catch(e: SessionRenewalException) { assertTrue(e.message.orEmpty().contains("未获取到刷新 Cookie")) }
 }
 @Test fun usesSameOriginHeadersAndDetachesBrowserCookies() {
  val headers=sessionRenewalHeaders(site)
  assertEquals("https://moyuu.cc",headers["Origin"])
  assertEquals("https://moyuu.cc/",headers["Referer"])
  assertFalse(headers.containsKey("Authorization"))
  val resets=webLoginSessionResetCookies(site.url)
  assertEquals(3,resets.size)
  assertTrue(resets.all { (url,value) -> isLoginOrigin(url,site.url) && value.contains("Max-Age=0") })
  assertTrue(resets.first().second.contains("new_api_refresh="))
  assertTrue(resets.first().second.contains("Path=/api/user/auth"))
  assertTrue(webLoginSessionResetCookies("https://moyuu.cc.evil.test").isEmpty())
 }
}
