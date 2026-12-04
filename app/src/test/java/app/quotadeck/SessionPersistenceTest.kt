package app.quotadeck

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SessionPersistenceTest {
 private val original=Site(id="one",name="Moyuu",url="https://moyuu.cc",key="old",account=true,cookie="new_api_refresh=old")
 private val renewed=original.copy(key="new",cookie="new_api_refresh=new")
 private val other=original.copy(id="two",url="https://wkapi.pro",key="other")

 @Test fun transientDiskFailureRetriesNewSnapshotWithoutAnotherNetworkRequest() = runBlocking {
  var state=AppState(sites=listOf(original,other))
  var attempts=0
  var disk=listOf(original,other)
  val waits=mutableListOf<Long>()
  val result=persistSessionRotation(original,renewed,{state},{state=it},write={ sites ->
   assertEquals(renewed,state.sites.first())
   assertTrue(state.sessionSaveErrors.containsKey(original.id))
   if(++attempts<3) throw StorageWriteException(StorageWriteStage.COMMIT,IllegalStateException("private"))
   disk=sites
  },pause={waits.add(it)})
  assertEquals(renewed,result)
  assertEquals(listOf(renewed,other),disk)
  assertEquals(listOf(400L,1200L),waits)
  assertTrue(state.sessionSaveErrors.isEmpty())
 }

 @Test fun permanentFailureRetainsNewestCookieAndManualRetryOnlyWritesDisk() = runBlocking {
  var state=AppState(sites=listOf(original))
  var attempts=0
  persistSessionRotation(original,renewed,{state},{state=it},write={
   attempts++
   throw StorageWriteException(StorageWriteStage.ENCRYPT,java.security.ProviderException("private-cookie"))
  },pause={})
  assertEquals(3,attempts)
  assertEquals(renewed,state.sites.single())
  val warning=state.sessionSaveErrors.getValue(original.id)
  assertTrue(warning.contains("ENCRYPT/OTHER/PROVIDER_ERROR"))
  assertFalse(warning.contains("private-cookie"))
  var disk: List<Site>?=null
  assertTrue(persistPendingSessions({state},{state=it},write={disk=it},pause={}))
  assertEquals(renewed,disk!!.single())
  assertTrue(state.sessionSaveErrors.isEmpty())
 }

 @Test fun failedSaveNeverRevertsAnotherSuccessfulRotation() = runBlocking {
  var state=AppState(sites=listOf(original,other))
  persistSessionRotation(original,renewed,{state},{state=it},write={error("disk")},pause={})
  val second=other.copy(key="second-new",cookie="new_api_refresh=second-new")
  var disk: List<Site>?=null
  persistSessionRotation(other,second,{state},{state=it},write={disk=it},pause={})
  assertEquals(listOf(renewed,second),disk)
  assertTrue(state.sessionSaveErrors.isEmpty())
 }

 @Test fun removedOrEditedSiteCannotBeOverwrittenByLateRotation() = runBlocking {
  for(sites in listOf(emptyList(),listOf(original.copy(name="edited")))) {
   var state=AppState(sites=sites)
   assertNull(persistSessionRotation(original,renewed,{state},{state=it},write={fail("must not write")},pause={}))
   assertEquals(sites,state.sites)
   assertTrue(state.sessionSaveErrors.isEmpty())
  }
 }

 @Test fun noPendingWritesDoesNotTouchVault() = runBlocking {
  val state=AppState(sites=listOf(original))
  assertTrue(persistPendingSessions({state},{fail("must not publish")},write={fail("must not write")},pause={}))
 }
}
