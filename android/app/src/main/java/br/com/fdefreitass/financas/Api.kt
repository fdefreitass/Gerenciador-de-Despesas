package br.com.fdefreitass.financas

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.URL
import java.net.HttpURLConnection
import java.time.YearMonth

data class Session(val userId:String,val token:String,val refreshToken:String)
class ApiError(val status:Int):Exception("Falha de comunicação ($status).")
object Api {
 private val base=BuildConfig.SUPABASE_URL
 private val key=BuildConfig.SUPABASE_KEY
 private suspend fun request(path:String, method:String="GET", token:String?=null, body:JSONObject?=null):String=withContext(Dispatchers.IO) {
  val conn=URL(base+path).openConnection() as HttpURLConnection
  try {
   conn.requestMethod=method; conn.connectTimeout=15000; conn.readTimeout=15000
   conn.instanceFollowRedirects=false
   conn.setRequestProperty("apikey",key)
   conn.setRequestProperty("Accept","application/json")
   if(token!=null) conn.setRequestProperty("Authorization","Bearer "+token)
   if(method=="PATCH"||method=="DELETE") conn.setRequestProperty("Prefer","return=representation")
   if(body!=null) {
    conn.doOutput=true;conn.setRequestProperty("Content-Type","application/json")
    conn.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
   }
   val status=conn.responseCode
   if(status !in 200..299) throw ApiError(status)
   conn.inputStream?.bufferedReader()?.use{it.readText()} ?: ""
  } finally {conn.disconnect()}
 }
 private fun session(body:String):Session {
  val j=JSONObject(body)
  return Session(j.getJSONObject("user").getString("id"),j.getString("access_token"),j.getString("refresh_token"))
 }
 suspend fun login(email:String,password:String)=session(request("/auth/v1/token?grant_type=password","POST",body=JSONObject().put("email",email).put("password",password)))
 suspend fun logout(s:Session){request("/auth/v1/logout?scope=local","POST",s.token)}
 private suspend fun pages(path:String,s:Session):List<JSONObject> {
  val all=mutableListOf<JSONObject>();var offset=0
  while(true){
   val j=JSONArray(request(path+"&limit=500&offset="+offset,token=s.token))
   for(i in 0 until j.length())all.add(j.getJSONObject(i))
   if(j.length()<500)return all
   offset+=j.length()
  }
 }
 suspend fun load(s:Session,month:YearMonth):MonthData {
  val (start,end)=monthBounds(month)
  val entries=pages("/rest/v1/transactions?select=id,kind,description,category,amount_cents,occurred_on,status,payment_source_id&user_id=eq."+s.userId+"&occurred_on=gte."+start+"&occurred_on=lt."+end+"&order=occurred_on.desc,id.asc",s).map{j->Entry(j.getString("id"),j.getString("kind"),j.getString("description"),j.getString("category"),j.getLong("amount_cents"),j.getString("occurred_on"),j.getString("status"),if(j.isNull("payment_source_id"))null else j.getString("payment_source_id"))}
  val sources=pages("/rest/v1/payment_sources?select=id,name,kind,archived&user_id=eq."+s.userId+"&order=name.asc,id.asc",s).map{j->Source(j.getString("id"),j.getString("name"),j.getString("kind"),j.getBoolean("archived"))}
  return MonthData(entries,sources)
 }
 suspend fun save(s:Session,d:Draft) {
  require(d.description.trim().isNotEmpty()) {"Informe a descrição."}
  require(d.description.trim().length<=120)
  java.time.LocalDate.parse(d.date)
  val body=JSONObject().put("kind",d.kind).put("description",d.description.trim()).put("category",d.category).put("amount_cents",parseCents(d.amount)).put("occurred_on",d.date).put("status",d.status).put("payment_source_id",d.sourceId?:JSONObject.NULL)
  if(d.id==null) request("/rest/v1/transactions","POST",s.token,body.put("user_id",s.userId))
  else {
   val r=request("/rest/v1/transactions?id=eq."+d.id+"&user_id=eq."+s.userId,"PATCH",s.token,body)
   require(JSONArray(r).length()==1) {"Lançamento não encontrado."}
  }
 }
 suspend fun delete(s:Session,id:String){
  val r=request("/rest/v1/transactions?id=eq."+id+"&user_id=eq."+s.userId,"DELETE",s.token)
  require(JSONArray(r).length()==1) {"Lançamento não encontrado."}
 }
}
