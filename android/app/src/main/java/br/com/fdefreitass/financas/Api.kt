package br.com.fdefreitass.financas

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.URL
import java.net.HttpURLConnection
import java.time.YearMonth
import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Session(val userId:String,var token:String,var refreshToken:String,var expiresAt:Long)
class ApiError(val status:Int):Exception("Falha de comunicação ($status).")
object Api {
 private val base=BuildConfig.SUPABASE_URL
 private val key=BuildConfig.SUPABASE_KEY
 private lateinit var vault:SessionVault
 private val refreshLock=Mutex()
 fun init(context:Context){vault=SessionVault(context)}
 fun forget(){runCatching{vault.clear()}}
 private fun persist(s:Session){try{vault.save(s.refreshToken)}catch(_:Exception){forget()}}
 private fun now()=System.currentTimeMillis()/1000
 private suspend fun request(path:String, method:String="GET", token:String?=null, body:JSONObject?=null,prefer:String?=null):String=withContext(Dispatchers.IO) {
  val conn=URL(base+path).openConnection() as HttpURLConnection
  try {
   conn.requestMethod=method; conn.connectTimeout=15000; conn.readTimeout=15000
   conn.instanceFollowRedirects=false
   conn.setRequestProperty("apikey",key)
   conn.setRequestProperty("Accept","application/json")
   if(token!=null) conn.setRequestProperty("Authorization","Bearer "+token)
   if(method=="PATCH"||method=="DELETE") conn.setRequestProperty("Prefer","return=representation")
   if(prefer!=null)conn.setRequestProperty("Prefer",prefer)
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
  return Session(j.getJSONObject("user").getString("id"),j.getString("access_token"),j.getString("refresh_token"),j.optLong("expires_at",now()+j.optLong("expires_in",3600)))
 }
 private suspend fun refresh(token:String):Session {
  try{return session(request("/auth/v1/token?grant_type=refresh_token","POST",body=JSONObject().put("refresh_token",token)))}
  catch(e:ApiError){if(e.status in listOf(400,401,403)){forget();throw ApiError(401)};throw e}
 }
 suspend fun login(email:String,password:String):Session=refreshLock.withLock{
  val s=session(request("/auth/v1/token?grant_type=password","POST",body=JSONObject().put("email",email).put("password",password)))
  persist(s);s
 }
 suspend fun restore():Session?=refreshLock.withLock{
  val token=try{vault.read()}catch(_:Exception){forget();null}
  if(token==null)null else try{refresh(token).also{persist(it)}}catch(e:ApiError){if(e.status==401)null else throw e}
 }
 private suspend fun valid(s:Session):String=refreshLock.withLock{
  if(s.expiresAt<=now()+60){
   val next=refresh(s.refreshToken)
   require(next.userId==s.userId)
   s.token=next.token;s.refreshToken=next.refreshToken;s.expiresAt=next.expiresAt
   persist(s)
  }
  s.token
 }
 suspend fun logout(s:Session){try{request("/auth/v1/logout?scope=local","POST",valid(s))}finally{forget()}}
 private suspend fun pages(path:String,s:Session):List<JSONObject> {
  val all=mutableListOf<JSONObject>();var offset=0
  while(true){
   val j=JSONArray(request(path+"&limit=500&offset="+offset,token=valid(s)))
   for(i in 0 until j.length())all.add(j.getJSONObject(i))
   if(j.length()<500)return all
   offset+=j.length()
  }
 }
 suspend fun load(s:Session,month:YearMonth):MonthData {
  val (start,end)=monthBounds(month)
  val entries=pages("/rest/v1/transactions?select=id,kind,description,category,amount_cents,occurred_on,status,payment_source_id,series_index,series_count,series_mode,purchase_on,subcategory&user_id=eq."+s.userId+"&occurred_on=gte."+start+"&occurred_on=lt."+end+"&order=occurred_on.desc,id.asc",s).map{j->Entry(j.getString("id"),j.getString("kind"),j.getString("description"),j.getString("category"),j.getLong("amount_cents"),j.getString("occurred_on"),j.getString("status"),if(j.isNull("payment_source_id"))null else j.getString("payment_source_id"),if(j.isNull("series_index"))null else j.getInt("series_index"),if(j.isNull("series_count"))null else j.getInt("series_count"),if(j.isNull("series_mode"))null else j.getString("series_mode"),if(j.isNull("purchase_on"))null else j.getString("purchase_on"),if(j.isNull("subcategory"))null else j.getString("subcategory"))}
  val sources=pages("/rest/v1/payment_sources?select=id,name,kind,archived,closing_day,due_day&user_id=eq."+s.userId+"&order=name.asc,id.asc",s).map{j->Source(j.getString("id"),j.getString("name"),j.getString("kind"),j.getBoolean("archived"),if(j.isNull("closing_day"))null else j.getInt("closing_day"),if(j.isNull("due_day"))null else j.getInt("due_day"))}
  val json=JSONArray(request("/rest/v1/rpc/card_invoice_overview","POST",valid(s),JSONObject().put("p_month",start)))
  val cards=(0 until json.length()).map{i->val j=json.getJSONObject(i);CardInvoice(j.getString("id"),j.getString("name"),j.getBoolean("archived"),if(j.isNull("credit_limit_cents"))null else j.getLong("credit_limit_cents"),if(j.isNull("closing_day"))null else j.getInt("closing_day"),if(j.isNull("due_day"))null else j.getInt("due_day"),j.getLong("month_total"),j.getLong("month_pending"),j.getLong("month_settled"),j.getLong("total_planned"))}
  return MonthData(entries,sources,cards)
 }
 suspend fun save(s:Session,d:Draft) {
  require(d.description.trim().isNotEmpty()) {"Informe a descrição."}
  require(d.description.trim().length<=120)
  java.time.LocalDate.parse(d.date)
  val body=JSONObject().put("kind",d.kind).put("description",d.description.trim()).put("category",d.category).put("subcategory",d.subcategory?:JSONObject.NULL).put("amount_cents",parseCents(d.amount)).put("occurred_on",d.date).put("status",d.status).put("payment_source_id",d.sourceId?:JSONObject.NULL)
  if(d.id==null) request("/rest/v1/transactions","POST",valid(s),body.put("user_id",s.userId))
  else {
   val r=request("/rest/v1/transactions?id=eq."+d.id+"&user_id=eq."+s.userId,"PATCH",valid(s),body)
   require(JSONArray(r).length()==1) {"Lançamento não encontrado."}
  }
 }
 suspend fun delete(s:Session,id:String){
  val r=request("/rest/v1/transactions?id=eq."+id+"&user_id=eq."+s.userId,"DELETE",valid(s))
  require(JSONArray(r).length()==1) {"Lançamento não encontrado."}
 }

 suspend fun addSource(s:Session,name:String,kind:String){
  require(name.trim().length in 1..60)
  require(kind in listOf("bank","cash","credit_card","other"))
  request("/rest/v1/payment_sources","POST",valid(s),JSONObject().put("name",name.trim()).put("kind",kind).put("user_id",s.userId))
 }
 suspend fun archiveSource(s:Session,source:Source){
  val r=request("/rest/v1/payment_sources?id=eq."+source.id+"&user_id=eq."+s.userId,"PATCH",valid(s),JSONObject().put("archived",!source.archived))
  require(JSONArray(r).length()==1)
 }

 suspend fun createSeries(s:Session,d:SeriesDraft){
  require(d.description.trim().length in 1..120)
  val n=d.count.toInt();require(n in 2..60)
  val cents=parseCents(d.amount);require(d.mode!="installment"||cents>=n)
  val date=java.time.LocalDate.parse(d.date);require(date.year in 1900..2100)
  val body=JSONObject().put("p_id",d.requestId).put("p_mode",d.mode).put("p_count",n).put("p_amount_cents",cents).put("p_kind",d.kind).put("p_description",d.description.trim()).put("p_category",d.category).put("p_subcategory",d.subcategory?:JSONObject.NULL).put("p_first_date",d.date).put("p_source_id",d.sourceId?:JSONObject.NULL)
  request("/rest/v1/rpc/create_transaction_series_v124","POST",valid(s),body)
 }

 suspend fun createCardPurchase(s:Session,id:String,card:Source,purchase:String,count:Int,total:Long,description:String,category:String,subcategory:String?):String{
  val first=cyclePreview(card,purchase)?:error("Confira o ciclo do cartão.")
  require(count in 1..60&&cyclePreview(card,purchase,count-1)!=null&&total>=count)
  val body=JSONObject().put("p_id",id).put("p_card",card.id).put("p_purchase",purchase).put("p_count",count).put("p_total",total).put("p_description",description.trim()).put("p_category",category).put("p_subcategory",subcategory?:JSONObject.NULL).put("p_first",first.toString()).put("p_day",card.due!!)
  request("/rest/v1/rpc/create_card_purchase_v124","POST",valid(s),body)
  return first.toString()
 }
 suspend fun configureCard(s:Session,id:String,limit:Long,closing:Int,due:Int){
  require(limit in 1L..99999999999L&&closing in 1..31&&due in 1..31)
  val body=JSONObject().put("credit_limit_cents",limit).put("closing_day",closing).put("due_day",due)
  val r=request("/rest/v1/payment_sources?id=eq."+id+"&user_id=eq."+s.userId+"&kind=eq.credit_card","PATCH",valid(s),body)
  require(JSONArray(r).length()==1)
 }
 suspend fun settleCard(s:Session,id:String,month:YearMonth,expected:Long){
  require(expected>0)
  request("/rest/v1/rpc/settle_card_invoice","POST",valid(s),JSONObject().put("p_card",id).put("p_month",month.atDay(1).toString()).put("p_expected",expected))
 }

 suspend fun payLinkedInvoice(s:Session,id:String,card:String,account:String,month:YearMonth,date:String,expected:Long,amount:Long){
  require(expected>0)
  request("/rest/v1/rpc/pay_card_invoice_v122","POST",valid(s),JSONObject().put("p_id",id).put("p_card",card).put("p_account",account).put("p_month",month.atDay(1).toString()).put("p_paid_on",date).put("p_expected",expected).put("p_amount",amount))
 }
 suspend fun voidLinkedPayment(s:Session,id:String){
  request("/rest/v1/rpc/void_card_payment_v122","POST",valid(s),JSONObject().put("p_id",id))
 }
 suspend fun linkedPayments(s:Session,date:String):List<LinkedPayment>{
  val j=JSONObject(request("/rest/v1/rpc/account_position","POST",valid(s),JSONObject().put("p_as_of",date)))
  val a=j.optJSONArray("card_payments")?:JSONArray()
  return (0 until a.length()).map{i->val x=a.getJSONObject(i);LinkedPayment(x.getString("id"),x.getString("account_name"),x.getString("card_name"),x.getLong("amount_cents"),x.getString("paid_on"),x.getString("invoice_month"),!x.isNull("voided_at"))}
 }
 suspend fun projection(s:Session,month:YearMonth,count:Int):List<ProjectionMonth>{
  require(count in 1..12)
  val response=JSONArray(request("/rest/v1/rpc/monthly_financial_projection","POST",valid(s),JSONObject().put("p_start",month.atDay(1).toString()).put("p_months",count)))
  return (0 until response.length()).map{i->val j=response.getJSONObject(i);ProjectionMonth(java.time.LocalDate.parse(j.getString("month")),j.getLong("income"),j.getLong("expense"),j.getLong("realized"),j.getLong("projected"),j.getLong("cumulative"),j.getInt("entries"))}
 }

 suspend fun planning(s:Session,month:YearMonth):Planning {
  val j=JSONObject(request("/rest/v1/rpc/planning_overview","POST",valid(s),JSONObject().put("p_month",month.atDay(1).toString())))
  val b=j.getJSONArray("budgets");val g=j.getJSONArray("goals")
  return Planning((0 until b.length()).map{i->val x=b.getJSONObject(i);Budget(x.getString("category"),x.getLong("limit_cents"),x.getLong("committed"),x.getLong("realized"))},(0 until g.length()).map{i->val x=g.getJSONObject(i);SavingsGoal(x.getString("id"),x.getString("name"),x.getLong("target_cents"),x.getLong("saved"),if(x.isNull("due_date"))null else x.getString("due_date"))})
 }
 suspend fun saveBudget(s:Session,month:YearMonth,category:String,limit:Long){
  require(limit in 1L..99999999999L)
  request("/rest/v1/monthly_budgets?on_conflict=user_id,month,category","POST",valid(s),JSONObject().put("user_id",s.userId).put("month",month.atDay(1).toString()).put("category",category).put("limit_cents",limit),prefer="resolution=merge-duplicates,return=minimal")
 }
 suspend fun deleteBudget(s:Session,month:YearMonth,category:String){
  val encoded=java.net.URLEncoder.encode(category,Charsets.UTF_8.name()).replace("+","%20")
  request("/rest/v1/monthly_budgets?user_id=eq."+s.userId+"&month=eq."+month.atDay(1)+"&category=eq."+encoded,"DELETE",valid(s))
 }
 suspend fun createGoal(s:Session,id:String,name:String,target:Long,due:String?){
  require(name.trim().length in 1..80&&target in 1L..99999999999L)
  if(due!=null)java.time.LocalDate.parse(due)
  request("/rest/v1/savings_goals?on_conflict=id","POST",valid(s),JSONObject().put("id",id).put("user_id",s.userId).put("name",name.trim()).put("target_cents",target).put("due_date",due?:JSONObject.NULL),prefer="resolution=ignore-duplicates,return=minimal")
 }
 suspend fun contribute(s:Session,id:String,goal:String,amount:Long,date:String,note:String=""){
  require(amount in 1L..99999999999L)
  request("/rest/v1/goal_contributions?on_conflict=id","POST",valid(s),JSONObject().put("id",id).put("user_id",s.userId).put("goal_id",goal).put("amount_cents",amount).put("occurred_on",date).put("note",note.trim()),prefer="resolution=ignore-duplicates,return=minimal")
 }
 suspend fun deleteGoal(s:Session,id:String){
  request("/rest/v1/savings_goals?id=eq."+id+"&user_id=eq."+s.userId,"DELETE",valid(s))
 }

 suspend fun report(s:Session,month:YearMonth,count:Int):FinancialReport{
  require(count==1||count==12)
  val start=if(count==12)month.withMonth(1) else month
  val j=JSONObject(request("/rest/v1/rpc/financial_report","POST",valid(s),JSONObject().put("p_start",start.atDay(1).toString()).put("p_months",count)))
  val m=j.getJSONArray("months");val g=j.getJSONArray("categories");val t=j.getJSONObject("totals")
  return FinancialReport(java.time.LocalDate.parse(j.getString("start")),java.time.LocalDate.parse(j.getString("end_exclusive")),java.time.LocalDate.parse(j.getString("prior_start")),(0 until m.length()).map{i->val x=m.getJSONObject(i);ProjectionMonth(java.time.LocalDate.parse(x.getString("month")),x.getLong("income"),x.getLong("expense"),x.getLong("realized"),x.getLong("projected"),x.getLong("cumulative"),x.getInt("entries"))},(0 until g.length()).map{i->val x=g.getJSONObject(i);ReportCategory(x.getString("category"),x.getLong("current_cents"),x.getLong("settled_cents"),x.getLong("prior_cents"))},t.getLong("income"),t.getLong("expense"),t.getLong("settled_income"),t.getLong("settled_expense"),t.getLong("entries"))
 }

 suspend fun alerts(s:Session,days:Int):AlertSnapshot{
  require(days in listOf(3,7,15))
  val j=JSONObject(request("/rest/v1/rpc/financial_alerts","POST",valid(s),JSONObject().put("p_today",java.time.LocalDate.now().toString()).put("p_days",days)))
  val a=j.getJSONArray("alerts")
  return AlertSnapshot(j.getLong("total"),(0 until a.length()).map{i->val x=a.getJSONObject(i);FinancialAlert(x.getString("id"),x.getString("kind"),x.getString("severity"),x.getString("title"),x.getString("due_date"),x.getLong("amount"),x.getLong("items"))})
 }

 suspend fun accountPosition(s:Session,date:String):AccountPosition{
  val j=JSONObject(request("/rest/v1/rpc/account_position","POST",valid(s),JSONObject().put("p_as_of",date)))
  val a=j.getJSONArray("accounts");val t=j.getJSONArray("transfers")
  return AccountPosition(j.getString("as_of"),(0 until a.length()).map{i->val x=a.getJSONObject(i);AccountBalance(x.getString("id"),x.getString("name"),x.getBoolean("archived"),x.getString("kind"),if(x.isNull("opening_date"))null else x.getString("opening_date"),if(x.isNull("opening_cents"))null else x.getLong("opening_cents"),if(x.isNull("balance"))null else x.getLong("balance"))},j.getLong("total"),j.getInt("configured"),(0 until t.length()).map{i->val x=t.getJSONObject(i);AccountTransfer(x.getString("id"),x.getString("from_name"),x.getString("to_name"),x.getLong("amount_cents"),x.getString("occurred_on"),x.getString("description"))})
 }
 suspend fun saveOpening(s:Session,a:AccountBalance,date:String,amount:Long){
  require(java.time.LocalDate.parse(date)<=java.time.LocalDate.now())
  require(amount in -99999999999L..99999999999L)
  if(a.openingDate==null)request("/rest/v1/account_openings","POST",valid(s),JSONObject().put("user_id",s.userId).put("source_id",a.id).put("opening_date",date).put("opening_cents",amount))
  else {
   val r=request("/rest/v1/account_openings?user_id=eq."+s.userId+"&source_id=eq."+a.id,"PATCH",valid(s),JSONObject().put("opening_cents",amount))
   require(JSONArray(r).length()==1)
  }
 }
 suspend fun transfer(s:Session,id:String,from:String,to:String,date:String,amount:Long,description:String){
  require(from!=to&&amount in 1L..99999999999L&&description.length<=120)
  require(java.time.LocalDate.parse(date)<=java.time.LocalDate.now())
  request("/rest/v1/account_transfers?on_conflict=id","POST",valid(s),JSONObject().put("id",id).put("user_id",s.userId).put("from_id",from).put("to_id",to).put("occurred_on",date).put("amount_cents",amount).put("description",description),prefer="resolution=ignore-duplicates,return=minimal")
 }
 suspend fun deleteTransfer(s:Session,id:String){
  val r=request("/rest/v1/account_transfers?id=eq."+id+"&user_id=eq."+s.userId,"DELETE",valid(s))
  require(JSONArray(r).length()==1)
 }
 suspend fun categoryCatalog(s:Session):CategoryCatalog{
  val a=pages("/rest/v1/custom_categories?select=kind,name,archived&user_id=eq."+s.userId+"&order=kind.asc,name.asc",s).map{CustomCategory(it.getString("kind"),it.getString("name"),it.getBoolean("archived"))}
  val b=pages("/rest/v1/custom_subcategories?select=kind,category,name,archived&user_id=eq."+s.userId+"&order=kind.asc,category.asc,name.asc",s).map{CustomSubcategory(it.getString("kind"),it.getString("category"),it.getString("name"),it.getBoolean("archived"))}
  return CategoryCatalog(a,b)
 }
 suspend fun addCategory(s:Session,kind:String,name:String,parent:String?=null){
  val body=JSONObject().put("user_id",s.userId).put("kind",kind).put("name",name.trim())
  if(parent!=null)body.put("category",parent)
  request("/rest/v1/"+(if(parent==null)"custom_categories" else "custom_subcategories"),"POST",valid(s),body)
 }
 suspend fun archiveCategory(s:Session,kind:String,name:String,archived:Boolean,parent:String?=null){
  fun enc(v:String)=java.net.URLEncoder.encode(v,Charsets.UTF_8.name()).replace("+","%20")
  val table=if(parent==null)"custom_categories" else "custom_subcategories"
  val path="/rest/v1/"+table+"?user_id=eq."+s.userId+"&kind=eq."+enc(kind)+"&name=eq."+enc(name)+(parent?.let{"&category=eq."+enc(it)}?:"")
  val result=request(path,"PATCH",valid(s),JSONObject().put("archived",archived))
  require(JSONArray(result).length()==1)
 }

 suspend fun wealth(s:Session):JSONObject=JSONObject(request("/rest/v1/rpc/wealth_overview_v125","POST",valid(s),JSONObject()))
 suspend fun snapshotWealth(s:Session){request("/rest/v1/rpc/save_wealth_snapshot_v125","POST",valid(s),JSONObject())}
 suspend fun saveWealthItem(s:Session,id:String?,kind:String,name:String,cents:Long){
  require(kind in listOf("asset","investment","debt")&&name.trim().length in 1..80&&cents in 0L..99999999999L)
  val body=JSONObject().put("name",name.trim()).put("value_cents",cents)
  if(id==null)request("/rest/v1/wealth_items","POST",valid(s),body.put("user_id",s.userId).put("kind",kind))
  else require(JSONArray(request("/rest/v1/wealth_items?id=eq."+id+"&user_id=eq."+s.userId,"PATCH",valid(s),body)).length()==1)
 }
 suspend fun archiveWealthItem(s:Session,id:String,archived:Boolean){
  require(JSONArray(request("/rest/v1/wealth_items?id=eq."+id+"&user_id=eq."+s.userId,"PATCH",valid(s),JSONObject().put("archived",archived))).length()==1)
 }

 suspend fun goalHistory(s:Session,id:String,offset:Int):JSONObject=JSONObject(request("/rest/v1/rpc/goal_history_v126","POST",valid(s),JSONObject().put("p_goal",id).put("p_offset",offset)))
 suspend fun editGoal(s:Session,id:String,name:String,target:Long,due:String?){
  require(name.trim().length in 1..80&&target in 1L..99999999999L)
  if(due!=null)java.time.LocalDate.parse(due)
  val body=JSONObject().put("name",name.trim()).put("target_cents",target).put("due_date",due?:JSONObject.NULL)
  require(JSONArray(request("/rest/v1/savings_goals?id=eq."+id+"&user_id=eq."+s.userId,"PATCH",valid(s),body)).length()==1)
 }
 suspend fun editContribution(s:Session,id:String,goal:String,amount:Long,date:String,note:String){
  require(amount in 1L..99999999999L&&note.trim().length<=160)
  require(java.time.LocalDate.parse(date)<=java.time.LocalDate.now())
  val body=JSONObject().put("amount_cents",amount).put("occurred_on",date).put("note",note.trim())
  require(JSONArray(request("/rest/v1/goal_contributions?id=eq."+id+"&goal_id=eq."+goal+"&user_id=eq."+s.userId,"PATCH",valid(s),body)).length()==1)
 }
 suspend fun deleteContribution(s:Session,id:String,goal:String){
  require(JSONArray(request("/rest/v1/goal_contributions?id=eq."+id+"&goal_id=eq."+goal+"&user_id=eq."+s.userId,"DELETE",valid(s))).length()==1)
 }

 suspend fun profile(s:Session):UserProfile{
  val rows=JSONArray(request("/rest/v1/user_profiles?select=display_name,avatar_color&user_id=eq."+s.userId,token=valid(s)))
  return if(rows.length()==0)UserProfile() else rows.getJSONObject(0).let{UserProfile(it.getString("display_name"),it.getString("avatar_color"))}
 }
 suspend fun profileEmail(s:Session):String=JSONObject(request("/auth/v1/user",token=valid(s))).optString("email","")
 suspend fun saveProfile(s:Session,name:String,color:String):UserProfile{
  require(name.trim().length<=80&&color in profileColors.keys)
  val j=JSONObject(request("/rest/v1/rpc/save_profile_v132","POST",valid(s),JSONObject().put("p_name",name.trim()).put("p_color",color)))
  return UserProfile(j.getString("display_name"),j.getString("avatar_color"))
 }

}
