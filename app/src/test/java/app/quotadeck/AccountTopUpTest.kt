package app.quotadeck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountTopUpTest {
 private val site=Site(name="moyuu",url="https://moyuu.cc",key="mock-key",account=true,userId="7",cookie="mock-cookie")

 @Test fun opensConfiguredSiteWithoutCredentials() {
  assertEquals("https://moyuu.cc/console/topup",accountTopUpUrl(site))
  assertEquals("https://example.com:8443/new%20api/console/topup",accountTopUpUrl(site.copy(url="https://example.com:8443/new%20api/")))
  assertEquals("https://example.com/newapi/console/topup",accountTopUpUrl(site.copy(url="https://example.com/newapi/console/topup/")))
 }

 @Test fun onlyWalletAccountCardsHaveTopUp() {
  assertNull(accountTopUpUrl(site.copy(account=false)))
  assertNull(accountTopUpUrl(site.copy(subscription=true)))
 }

 @Test fun rejectsInvalidOrUnsafeSiteUrls() {
  listOf("http://moyuu.cc","https://user@moyuu.cc","https://moyuu.cc?a=b","https://moyuu.cc#test","https:invalid","https:///test").forEach {
   assertNull(it,accountTopUpUrl(site.copy(url=it)))
  }
 }
}
