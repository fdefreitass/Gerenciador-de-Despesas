package br.com.fdefreitass.financas

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  Api.init(applicationContext)
  val preferences=getSharedPreferences("analista_visual",MODE_PRIVATE)
  setContent {
   var theme by remember{mutableStateOf(preferences.getString("theme",null)?.takeIf{it in listOf("light","dark","system")}?:if(preferences.contains("dark")){if(preferences.getBoolean("dark",false))"dark" else "light"}else "system")}
   val dark=resolveTheme(theme,isSystemInDarkTheme())
   AnalistaTheme(dark){
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){App(lifecycle,theme,{next->theme=next;preferences.edit().putString("theme",next).apply()},{theme=if(dark)"light" else "dark";preferences.edit().putString("theme",theme).apply()}){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://gerenciador-de-despesas.pages.dev")))}}
   }
  }
 }
}
@Composable private fun App(lifecycle:Lifecycle,theme:String,onTheme:(String)->Unit,toggleTheme:()->Unit,openWeb:()->Unit){
 var session by remember {mutableStateOf<Session?>(null)}
 var restoring by remember{mutableStateOf(true)}
 var restoreError by remember{mutableStateOf(false)}
 var attempt by remember{mutableIntStateOf(0)}
 LaunchedEffect(attempt){
  restoring=true;restoreError=false
  try{session=Api.restore()}catch(e:CancellationException){throw e}catch(_:Exception){restoreError=true}finally{restoring=false}
 }
 val s=session
 when {
  restoring->Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
  restoreError->Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),verticalArrangement=Arrangement.Center){
   Text("Não foi possível restaurar sua sessão.");Button(onClick={attempt++}){Text("Tentar novamente")}
   TextButton(onClick={Api.forget();restoreError=false}){Text("Entrar novamente")}
  }
  s==null->Login(openWeb,toggleTheme){session=it}
  else->key(s.userId){Dashboard(s,lifecycle,theme,onTheme){Api.forget();session=null}}
 }
}
@Composable private fun Login(openWeb:()->Unit,toggleTheme:()->Unit,onLogin:(Session)->Unit){
 var email by remember{mutableStateOf("")};var password by remember{mutableStateOf("")}
 var busy by remember{mutableStateOf(false)};var error by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Spacer(Modifier.height(36.dp))
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){AnalistaBrand();QuickIcon("sun","Alternar tema",toggleTheme)}
  Spacer(Modifier.height(22.dp))
  Text("Sua vida financeira, com inteligência.",style=MaterialTheme.typography.headlineLarge)
  Text("Controle, planeje e evolua. Entre com a mesma conta da versão web.",color=MaterialTheme.colorScheme.onSurfaceVariant)
  OutlinedTextField(email,{email=it},label={Text("E-mail")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),modifier=Modifier.fillMaxWidth(),enabled=!busy)
  OutlinedTextField(password,{password=it},label={Text("Senha")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.fillMaxWidth(),enabled=!busy)
  Button(onClick={scope.launch{busy=true;error="";try{val s=Api.login(email.trim(),password);password="";onLogin(s)}catch(e:CancellationException){throw e}catch(e:Exception){error="Não foi possível entrar. Confira suas credenciais, a confirmação do e-mail e a conexão."}finally{busy=false}}},enabled=!busy&&email.isNotBlank()&&password.isNotEmpty(),modifier=Modifier.fillMaxWidth()){Text(if(busy)"Entrando…" else "Entrar")}
  TextButton(onClick=openWeb){Text("Criar conta ou recuperar senha na web")}
  if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
  Text("Ambiente de homologação. Use apenas dados fictícios.",style=MaterialTheme.typography.bodySmall)
 }
}
@Composable private fun Choice(label:String, selected:String, values:List<Pair<String,String>>, enabled:Boolean=true,onChange:(String)->Unit){
 var expanded by remember{mutableStateOf(false)}
 Column{Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant);Box{
  OutlinedButton(onClick={expanded=true},enabled=enabled,modifier=Modifier.fillMaxWidth()){Text(values.firstOrNull{it.first==selected}?.second?:selected)}
  DropdownMenu(expanded,{expanded=false}){values.forEach{v->DropdownMenuItem(text={Text(v.second)},onClick={expanded=false;onChange(v.first)})}}
 }}
}
private val sourceTypes=listOf("bank" to "Conta bancária","cash" to "Dinheiro","credit_card" to "Cartão de crédito","other" to "Outros")
@Composable private fun Dashboard(s:Session,lifecycle:Lifecycle,theme:String,onTheme:(String)->Unit,onLogout:()->Unit){
 var month by remember{mutableStateOf(YearMonth.now())}
 var data by remember{mutableStateOf<MonthData?>(null)}
 var loadedMonth by remember{mutableStateOf<YearMonth?>(null)}
 var draft by remember{mutableStateOf<Draft?>(null)}
 var deleting by remember{mutableStateOf<Entry?>(null)}
 var newSource by remember{mutableStateOf(false)}
 var cardSettings by remember{mutableStateOf<CardInvoice?>(null)}
 var payCard by remember{mutableStateOf<CardInvoice?>(null)}
 var cardLimit by remember{mutableStateOf("")}
 var cardClosing by remember{mutableStateOf("")}
 var cardDue by remember{mutableStateOf("")}
 var cardError by remember{mutableStateOf("")}
 var series by remember{mutableStateOf<SeriesDraft?>(null)}
 var seriesPending by remember{mutableStateOf(false)}
 var seriesError by remember{mutableStateOf("")}
 var sourceName by remember{mutableStateOf("")};var sourceKind by remember{mutableStateOf("bank")}
 var revision by remember{mutableIntStateOf(0)}
 var profile by remember(s.userId){mutableStateOf(UserProfile())}
 var profileReady by remember{mutableStateOf(false)}
 var profileError by remember{mutableStateOf("")}
 var profileOpen by remember{mutableStateOf(false)}
 LaunchedEffect(s.userId,revision){profileReady=false;profileError="";try{profile=Api.profile(s);profileReady=true}catch(e:CancellationException){throw e}catch(_:Exception){profileError="Não foi possível carregar o perfil. Atualize a tela."}}

 var catalog by remember(s.userId){mutableStateOf(CategoryCatalog())}
 var catalogError by remember{mutableStateOf("")}
 var catalogRevision by remember{mutableIntStateOf(0)}
 LaunchedEffect(s.userId,catalogRevision,revision){catalogError="";try{catalog=Api.categoryCatalog(s)}catch(e:CancellationException){throw e}catch(e:Exception){catalogError="Não foi possível carregar as categorias."}}
 val tourPreferences=LocalContext.current.getSharedPreferences("analista_onboarding",android.content.Context.MODE_PRIVATE)
 var tour by rememberSaveable(s.userId){mutableStateOf(!tourPreferences.getBoolean(onboardingKey(s.userId),false))}
 val settingsStorage=LocalContext.current.getSharedPreferences("analista_preferences",android.content.Context.MODE_PRIVATE)
 var prefs by remember(s.userId){mutableStateOf(readDevicePrefs(settingsStorage,s.userId))}
 var settingsOpen by remember{mutableStateOf(false)}
 var tab by remember{mutableIntStateOf(prefs.startTab)}
 var hidden by remember{mutableStateOf(prefs.hideHome)}
 fun updatePrefs(next:DevicePrefs){val v=normalizedPrefs(next);if(v.hideHome!=prefs.hideHome)hidden=v.hideHome;prefs=v;writeDevicePrefs(settingsStorage,s.userId,v)}
 val scroll=rememberScrollState()
 LaunchedEffect(tab){scroll.scrollTo(0)}
 var search by remember{mutableStateOf("")};var kindFilter by remember{mutableStateOf("")};var statusFilter by remember{mutableStateOf("")};var sourceFilter by remember{mutableStateOf("")}
 var loading by remember{mutableStateOf(true)};var saving by remember{mutableStateOf(false)};var error by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 val idle by rememberUpdatedState(!loading&&!saving&&draft==null&&deleting==null&&!newSource&&series==null&&cardSettings==null&&payCard==null&&!settingsOpen&&!profileOpen&&!tour)
 fun fail(e:Exception){if(e is ApiError&&e.status==401){onLogout()}else error="Não foi possível concluir. Confira a conexão e tente novamente."}
 LaunchedEffect(month,revision){
  loading=true
  if(loadedMonth!=month)data=null
  error=""
  try{data=Api.load(s,month);loadedMonth=month}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{loading=false}
 }
 DisposableEffect(lifecycle){
  val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME&&idle)revision++}
  lifecycle.addObserver(observer)
  onDispose{lifecycle.removeObserver(observer)}
 }
 LaunchedEffect(lifecycle){while(true){delay(60000);if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)&&idle)revision++}}
 val rows=if(loadedMonth==month)data?.entries.orEmpty() else emptyList()
 val sources=data?.sources.orEmpty()
 val shown=rows.filter{(kindFilter.isEmpty()||it.kind==kindFilter)&&(statusFilter.isEmpty()||it.status==statusFilter)&&(sourceFilter.isEmpty()||(sourceFilter=="unassigned"&&it.sourceId==null)||it.sourceId==sourceFilter)&&(it.description.contains(search,true)||it.category.contains(search,true))}
 val available=data!=null&&loadedMonth==month
 val expenses=rows.filter{it.kind=="expense"}.sumOf{it.cents}
 val income=rows.filter{it.kind=="income"}.sumOf{it.cents}
 fun addEntry(kind:String="expense"){error="";draft=Draft(kind=kind,category=categories.getValue(kind).first(),date=if(month==YearMonth.now())java.time.LocalDate.now().toString() else month.atDay(1).toString())}
 fun editEntry(r:Entry){draft=r.draft()}
 fun settle(r:Entry){scope.launch{saving=true;error="";try{Api.save(s,r.draft().copy(status="settled"));revision++}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{saving=false}}}
 if(tour){OnboardingScreen{destination->tourPreferences.edit().putBoolean(onboardingKey(s.userId),true).apply();tour=false;tab=destination};return}
 Scaffold(containerColor=MaterialTheme.colorScheme.background,bottomBar={
  Surface(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=12.dp,vertical=6.dp),shape=RoundedCornerShape(26.dp),color=MaterialTheme.colorScheme.surface,shadowElevation=8.dp){
   NavigationBar(containerColor=Color.Transparent,windowInsets=WindowInsets(0,0,0,0)){
    listOf("home" to "Início","list" to "Extrato","wallet" to "Contas","chart" to "Planejar","file" to "Relatórios").forEachIndexed{index,item->
     NavigationBarItem(selected=tab==index,onClick={tab=index},enabled=!saving,icon={AnalistaIcon(item.first)},label={Text(item.second,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)},colors=NavigationBarItemDefaults.colors(indicatorColor=MaterialTheme.colorScheme.primaryContainer,selectedIconColor=MaterialTheme.colorScheme.onPrimaryContainer,selectedTextColor=MaterialTheme.colorScheme.primary))
    }
   }
  }
 },floatingActionButton={if((tab==0||tab==1)&&available&&!loading&&!saving)FloatingActionButton(onClick={addEntry()},containerColor=MaterialTheme.colorScheme.primary,contentColor=MaterialTheme.colorScheme.onPrimary,shape=RoundedCornerShape(19.dp)){AnalistaIcon("plus",Modifier.size(28.dp).semantics{contentDescription="Novo lançamento"})}}){padding->
 Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(scroll).padding(horizontal=18.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   AnalistaBrand()
   Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
    QuickIcon("settings","Configurações",{settingsOpen=true},!saving)
    QuickIcon("bell","Alertas",{tab=5},!saving)
    QuickIcon("logout","Sair",{scope.launch{saving=true;try{Api.logout(s)}catch(e:CancellationException){throw e}catch(_:Exception){}finally{onLogout()}}},!saving&&!loading)
   }
  }
  if(tab==0)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
   Text(profileGreeting(profile.name),style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
   TextButton(onClick={profileOpen=true},enabled=profileReady&&!saving){ProfileAvatar(profile);Spacer(Modifier.width(6.dp));Text("Perfil")}
  }
  if(tab==0&&profileError.isNotBlank())Text(profileError,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
  if(tab==0)TextButton(onClick={tour=true},enabled=!saving){Text("Rever introdução")}
  Text("INTELIGÊNCIA FINANCEIRA PESSOAL",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,letterSpacing=1.2.sp)
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
   Text(listOf("Visão geral","Seu extrato","Contas e cartões","Seu planejamento","Relatórios","Seus alertas")[tab],style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f))
   if(tab==0)QuickIcon("eye",if(hidden)"Mostrar valores da visão geral" else "Ocultar valores da visão geral",{hidden=!hidden})
   Spacer(Modifier.width(5.dp))
   QuickIcon("refresh","Atualizar",{revision++},!saving&&!loading)
  }
  run {
   Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
    Row(Modifier.fillMaxWidth().padding(6.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
     TextButton(onClick={month=month.minusMonths(1)},enabled=!saving){Text("‹",style=MaterialTheme.typography.headlineSmall)}
     Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.forLanguageTag("pt-BR"))).replaceFirstChar{it.titlecase(Locale.forLanguageTag("pt-BR"))},fontWeight=FontWeight.SemiBold)
     TextButton(onClick={month=month.plusMonths(1)},enabled=!saving){Text("›",style=MaterialTheme.typography.headlineSmall)}
    }
   }
  }
  if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
  if(error.isNotBlank()){Text(error,color=MaterialTheme.colorScheme.error);TextButton(onClick={revision++},enabled=!loading&&!saving){Text("Tentar novamente")}}
  when(tab){
   0->{
    PremiumOverview(s,month,revision,rows,data?.cards.orEmpty(),available&&!loading,hidden,available&&!saving&&!loading,{addEntry(it)},{tab=it})
    OutlinedButton(onClick={seriesPending=false;seriesError="";series=SeriesDraft(date=if(month==YearMonth.now())java.time.LocalDate.now().toString() else month.atDay(1).toString())},enabled=available&&!loading&&!saving,modifier=Modifier.fillMaxWidth()){Text("Parcelamentos e recorrências")}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Recentes",style=MaterialTheme.typography.titleLarge);TextButton(onClick={tab=1}){Text("Ver todos")}}
    if(hidden)Text("Valores da visão geral ocultos. Acesse o extrato para consultar lançamentos.",style=MaterialTheme.typography.bodySmall)
    else {
     if(available&&rows.isEmpty())Text("Nenhum lançamento neste mês.")
     rows.take(5).forEach{r->EntryCard(r,sources,!saving&&!loading,{editEntry(r)},{deleting=r},{settle(r)})}
    }
   }
   1->{
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={addEntry()},enabled=available&&!saving&&!loading,modifier=Modifier.weight(1f)){Text("+ Novo")};OutlinedButton(onClick={seriesPending=false;seriesError="";series=SeriesDraft(date=if(month==YearMonth.now())java.time.LocalDate.now().toString() else month.atDay(1).toString())},enabled=available&&!loading&&!saving,modifier=Modifier.weight(1f)){Text("Parcelamentos")}}
    OutlinedTextField(search,{search=it},label={Text("Buscar descrição ou categoria")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Box(Modifier.weight(1f)){Choice("Tipo",kindFilter,listOf("" to "Todos","income" to "Receitas","expense" to "Despesas")){kindFilter=it}}
     Box(Modifier.weight(1f)){Choice("Situação",statusFilter,listOf("" to "Todas","planned" to "Previstos","settled" to "Realizados")){statusFilter=it}}
    }
    Choice("Meio de pagamento",sourceFilter,listOf("" to "Todos","unassigned" to "Sem vínculo")+sources.map{it.id to it.name}){sourceFilter=it}
    Text(if(available)shown.size.toString()+" lançamentos" else "—",style=MaterialTheme.typography.labelLarge)
    if(available&&shown.isEmpty())Text("Nenhum lançamento encontrado.")
    shown.forEach{r->EntryCard(r,sources,!saving&&!loading,{editEntry(r)},{deleting=r},{settle(r)})}
   }
   2->{
    AccountPositionPanel(s,revision)
    LinkedPaymentHistory(s,revision){revision++}
    Text("Cadastre apenas nomes dos meios de pagamento, sem senhas ou números de cartão.")
    Button(onClick={sourceName="";sourceKind="bank";newSource=true},enabled=available&&!saving&&!loading,modifier=Modifier.fillMaxWidth()){Text("+ Adicionar conta ou cartão")}
    if(available&&sources.isEmpty())Text("Você ainda não cadastrou meios de pagamento.")
    sources.sortedBy{it.archived}.forEach{source->
     Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
      Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
       Column(Modifier.weight(1f)){Text(source.name,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold);Text((sourceTypes.find{it.first==source.kind}?.second?:source.kind)+if(source.archived)" · Arquivado" else "",style=MaterialTheme.typography.bodySmall)}
       TextButton(enabled=!saving&&!loading,onClick={scope.launch{saving=true;error="";try{Api.archiveSource(s,source);revision++}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{saving=false}}}){Text(if(source.archived)"Reativar" else "Arquivar")}
      }
     }
    }
    Text("Faturas e limites",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
    Text("Use o vencimento de cada parcela como data do lançamento. As faturas são estimativas por mês. Novas compras podem usar fechamento e vencimento automáticos. Datas existentes não são alteradas. Pagamentos integrais ou parciais debitam a conta escolhida. Uma compra só muda para realizada quando integralmente coberta.",style=MaterialTheme.typography.bodySmall)
    if(available&&data?.cards.orEmpty().isEmpty())Text("Cadastre um cartão para consultar suas faturas.")
    if(available)data?.cards.orEmpty().forEach{card->
     Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
      Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
       Text(card.name+if(card.archived)" · Arquivado" else "",fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleMedium)
       Text(money(card.total),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
       Text("Em aberto: "+money(card.pending)+" · Pago/realizado: "+money(card.settled))
       Text("Compromissos previstos em todos os meses: "+money(card.planned),style=MaterialTheme.typography.bodySmall)
       card.limit?.let{limit->Text("Limite cadastrado: "+money(limit));Text("Diferença estimada: "+money(limit-card.planned));Text("Não é o limite disponível informado pelo banco.",style=MaterialTheme.typography.bodySmall)}
       if(card.closing!=null&&card.due!=null)Text("Fechamento dia "+card.closing+" · Vencimento dia "+card.due,style=MaterialTheme.typography.bodySmall)
       OutlinedButton(onClick={cardError="";cardSettings=card;cardLimit=card.limit?.let{java.math.BigDecimal.valueOf(it,2).toPlainString().replace('.',',')}?:"";cardClosing=card.closing?.toString()?:"";cardDue=card.due?.toString()?:""},enabled=!saving&&!loading,modifier=Modifier.fillMaxWidth()){Text("Configurar cartão")}
       if(card.pending>0)Button(onClick={cardError="";payCard=card},enabled=!saving&&!loading,modifier=Modifier.fillMaxWidth()){Text("Registrar pagamento")}
      }
     }
    }
   }
   3->{
    PlanningPanel(s,month,revision,catalog){revision++}
    WealthPanel(s,revision)
    CategoryManager(s,catalog,catalogError){catalogRevision++}
    ProjectionPanel(s,month,revision)
    Text("Despesas por categoria",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
    Metric("Despesas previstas e realizadas",if(available)money(expenses) else "—",MaterialTheme.colorScheme.primary,Modifier.fillMaxWidth())
    val groups=rows.filter{it.kind=="expense"}.groupBy{it.category}.mapValues{(_,v)->v.sumOf{it.cents}}.toList().sortedByDescending{it.second}
    if(available&&groups.isEmpty())Text("Nenhuma despesa registrada neste período.")
    groups.forEach{(category,cents)->
     Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
      Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(category,fontWeight=FontWeight.SemiBold);Text(money(cents))}
       LinearProgressIndicator(progress={if(expenses>0)(cents.toDouble()/expenses).toFloat().coerceIn(0f,1f) else 0f},modifier=Modifier.fillMaxWidth())
       Text(if(expenses>0)String.format(Locale.forLanguageTag("pt-BR"),"%.1f%% das despesas",cents.toDouble()*100/expenses) else "0%",style=MaterialTheme.typography.bodySmall)
      }
     }
    }
   }
   4->{FinancialReportPanel(s,month,revision)}
   5->{AlertCenter(s,revision,prefs.alertDays){updatePrefs(prefs.copy(alertDays=it))}}
  }
  Text("Homologação · utilize apenas dados fictícios.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
  Spacer(Modifier.height(70.dp))
 }}
 if(settingsOpen)SettingsDialog(prefs,theme,{updatePrefs(it)},onTheme,profileReady,{settingsOpen=false;profileOpen=true},{settingsOpen=false;tour=true},{settingsOpen=false})
 if(profileOpen)ProfileDialog(s,profile,{profile=it},{profileOpen=false})
 draft?.let{d->EntryDialog(d,sources,catalog,saving,{draft=it},{draft=null},{
  scope.launch{saving=true;error="";try{val card=sources.find{it.id==d.sourceId};val date=if(d.id==null&&d.kind=="expense"&&d.autoCycle&&card?.configuredCard()==true)Api.createCardPurchase(s,d.requestId,card,d.date,1,parseCents(d.amount),d.description,d.category,d.subcategory)else{Api.save(s,d);d.date};draft=null;month=YearMonth.from(java.time.LocalDate.parse(date));revision++}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{saving=false}}
 },error)}
 deleting?.let{r->AlertDialog(onDismissRequest={if(!saving)deleting=null},title={Text("Excluir lançamento?")},text={Column{Text(r.description);if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)}},confirmButton={TextButton(enabled=!saving,onClick={scope.launch{saving=true;error="";try{Api.delete(s,r.id);deleting=null;revision++}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{saving=false}}}){Text("Excluir")}},dismissButton={TextButton(onClick={deleting=null},enabled=!saving){Text("Cancelar")}})}
 series?.let{d->SeriesDialog(d,sources,catalog,saving,seriesPending,seriesError,{series=it},{series=null;seriesPending=false},{
  scope.launch{
   saving=true;seriesPending=true;seriesError=""
   try{val card=sources.find{it.id==d.sourceId};val date=if(d.mode=="installment"&&d.autoCycle&&card?.configuredCard()==true)Api.createCardPurchase(s,d.requestId,card,d.date,d.count.toInt(),parseCents(d.amount),d.description,d.category,d.subcategory)else{Api.createSeries(s,d);d.date};series=null;seriesPending=false;month=YearMonth.from(java.time.LocalDate.parse(date));revision++}
   catch(e:CancellationException){throw e}catch(e:Exception){if(e is ApiError&&e.status==401)onLogout() else seriesError="Não foi possível confirmar. Tente novamente com os mesmos dados, ou confira o extrato antes de fechar."}
   finally{saving=false}
  }
 })}
 cardSettings?.let{card->
  AlertDialog(onDismissRequest={if(!saving)cardSettings=null},title={Text("Configurar "+card.name)},text={
   Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
    OutlinedTextField(cardLimit,{cardLimit=it},label={Text("Limite (R$)")},enabled=!saving,singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(cardClosing,{cardClosing=it.take(2)},label={Text("Dia de fechamento")},enabled=!saving,singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(cardDue,{cardDue=it.take(2)},label={Text("Dia de vencimento")},enabled=!saving,singleLine=true,modifier=Modifier.fillMaxWidth())
    if(cardError.isNotBlank())Text(cardError,color=MaterialTheme.colorScheme.error)
   }
  },confirmButton={TextButton(enabled=!saving,onClick={
   val limit=runCatching{parseCents(cardLimit)}.getOrNull()
   val closing=cardClosing.toIntOrNull();val due=cardDue.toIntOrNull()
   if(limit==null||closing==null||due==null||closing !in 1..31||due !in 1..31){cardError="Confira o limite e os dias (1 a 31)."}
   else scope.launch{saving=true;cardError="";try{Api.configureCard(s,card.id,limit,closing,due);cardSettings=null;revision++}catch(e:CancellationException){throw e}catch(e:Exception){if(e is ApiError&&e.status==401)onLogout() else cardError="Não foi possível salvar."}finally{saving=false}}
  }){Text("Salvar")}},dismissButton={TextButton(enabled=!saving,onClick={cardSettings=null}){Text("Cancelar")}})
 }
 payCard?.let{card->LinkedInvoiceDialog(s,card,month,{payCard=null;revision++},{payCard=null;revision++})}
 if(newSource)AlertDialog(onDismissRequest={if(!saving)newSource=false},title={Text("Novo meio de pagamento")},text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
  OutlinedTextField(sourceName,{sourceName=it.take(60)},label={Text("Nome")},enabled=!saving,modifier=Modifier.fillMaxWidth())
  Choice("Tipo",sourceKind,sourceTypes,!saving){sourceKind=it}
  if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(enabled=!saving&&sourceName.isNotBlank(),onClick={scope.launch{saving=true;error="";try{Api.addSource(s,sourceName,sourceKind);newSource=false;revision++}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{saving=false}}}){Text("Salvar")}},dismissButton={TextButton(onClick={newSource=false},enabled=!saving){Text("Cancelar")}})
}
@Composable private fun Metric(label:String,value:String,color:Color,modifier:Modifier=Modifier){
 Card(modifier=modifier,colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
   Text(label,style=MaterialTheme.typography.labelMedium);Text(value,color=color,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
  }
 }
}
@Composable private fun EntryCard(r:Entry,sources:List<Source>,enabled:Boolean,onEdit:()->Unit,onDelete:()->Unit,onSettle:()->Unit){
 Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
  Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Text(r.description,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
    Text((if(r.kind=="expense")"−" else "+")+money(r.cents),color=if(r.kind=="expense")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
   }
   Text(r.category+(r.subcategory?.let{" / "+it}?:"")+" · "+(r.purchaseOn?.let{"Compra "+it.split("-").reversed().joinToString("/")+" · Venc. "}?:"")+r.date.split("-").reversed().joinToString("/")+" · "+if(r.status=="planned")"Previsto" else "Realizado",style=MaterialTheme.typography.bodySmall)
   if(r.seriesIndex!=null)Text((if(r.seriesMode=="installment")"Parcela " else "Recorrência ")+r.seriesIndex+"/"+r.seriesCount,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
   sources.find{it.id==r.sourceId}?.let{Text(it.name,style=MaterialTheme.typography.bodySmall)}
   Row{TextButton(onClick=onEdit,enabled=enabled){Text("Editar")};if(r.status=="planned"&&r.purchaseOn==null)TextButton(onClick=onSettle,enabled=enabled){Text("Realizar")};TextButton(onClick=onDelete,enabled=enabled){Text("Excluir")}}
  }
 }
}
@Composable private fun EntryDialog(d:Draft,sources:List<Source>,catalog:CategoryCatalog,busy:Boolean,change:(Draft)->Unit,close:()->Unit,save:()->Unit,error:String){
 var invalid by remember{mutableStateOf("")}
 val card=sources.find{it.id==d.sourceId}
 val eligible=d.id==null&&d.kind=="expense"&&card?.configuredCard()==true
 val automatic=eligible&&d.autoCycle
 val due=if(automatic)cyclePreview(card,d.date) else null
 AlertDialog(onDismissRequest={if(!busy)close()},title={Text(if(d.id==null)"Novo lançamento" else "Editar lançamento")},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
   Choice("Tipo",d.kind,listOf("expense" to "Despesa","income" to "Receita"),!busy&&d.purchaseOn==null){change(d.copy(kind=it,category=categories.getValue(it).first(),subcategory=null))}
   OutlinedTextField(d.description,{change(d.copy(description=it.take(120)))},label={Text("Descrição")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
   OutlinedTextField(d.amount,{change(d.copy(amount=it))},label={Text("Valor (R$)")},textStyle=MaterialTheme.typography.headlineMedium,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth(),enabled=!busy)
   Choice("Categoria",d.category,categoryNames(d.kind,catalog,d.category).map{it to it},!busy){change(d.copy(category=it,subcategory=null))}
   Choice("Subcategoria (opcional)",d.subcategory?:"",listOf("" to "Sem subcategoria")+subNames(d.kind,d.category,catalog,d.subcategory).map{it to it},!busy){change(d.copy(subcategory=it.ifBlank{null}))}
   Choice("Conta ou cartão",d.sourceId?:"",listOf("" to "Sem vínculo")+sources.filter{!it.archived||it.id==d.sourceId}.map{it.id to it.name},!busy&&d.purchaseOn==null){change(d.copy(sourceId=it.takeIf{v->v.isNotEmpty()}))}
   if(eligible)Row(verticalAlignment=Alignment.CenterVertically){Checkbox(d.autoCycle,{change(d.copy(autoCycle=it))},enabled=!busy);Text("Calcular vencimento pelo cartão")}
   if(!automatic&&d.purchaseOn==null)Choice("Situação",d.status,listOf("settled" to "Realizado","planned" to "Previsto"),!busy){change(d.copy(status=it))}
   if(d.purchaseOn!=null)Text("Compra de ciclo automático: situação e cartão são preservados. Registre pagamentos na fatura.",style=MaterialTheme.typography.bodySmall)
   if(automatic)Text(if(due==null)"Confira a data da compra." else "Fatura: "+due.toString()+" · Prevista até a quitação.",style=MaterialTheme.typography.bodySmall)
   OutlinedTextField(d.date,{change(d.copy(date=it))},label={Text(if(automatic)"Data da compra (AAAA-MM-DD)" else "Data do lançamento (AAAA-MM-DD)")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
   if(invalid.isNotBlank()||error.isNotBlank())Text(invalid.ifBlank{error},color=MaterialTheme.colorScheme.error)
  }
 },confirmButton={TextButton(enabled=!busy,onClick={try{require(d.description.isNotBlank());parseCents(d.amount);java.time.LocalDate.parse(d.date);require(!automatic||due!=null);invalid="";save()}catch(_:Exception){invalid="Confira descrição, valor e data."}}){Text(if(busy)"Salvando…" else "Salvar")}},dismissButton={TextButton(onClick=close,enabled=!busy){Text("Cancelar")}})
}

@Composable private fun SeriesDialog(d:SeriesDraft,sources:List<Source>,catalog:CategoryCatalog,busy:Boolean,pending:Boolean,error:String,change:(SeriesDraft)->Unit,close:()->Unit,save:()->Unit){
 var invalid by remember{mutableStateOf("")}
 var confirmClose by remember{mutableStateOf(false)}
 val enabled=!busy&&!pending
 val preview=runCatching{seriesPreview(d)}.getOrDefault("")
 val card=sources.find{it.id==d.sourceId}
 val eligible=d.mode=="installment"&&card?.configuredCard()==true
 val automatic=eligible&&d.autoCycle
 val first=if(automatic)cyclePreview(card,d.date) else null
 val last=if(automatic)cyclePreview(card,d.date,(d.count.toIntOrNull()?:0)-1) else null
 fun dismiss(){if(!busy){if(pending)confirmClose=true else close()}}
 AlertDialog(onDismissRequest={dismiss()},title={Text("Parcelamentos e recorrências")},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("De 2 a 60 lançamentos mensais previstos. Cada item pode ser editado ou excluído separadamente.",style=MaterialTheme.typography.bodySmall)
   Choice("Modalidade",d.mode,listOf("installment" to "Compra parcelada","recurring" to "Lançamento recorrente"),enabled){change(d.copy(mode=it,kind="expense",category="Alimentação",subcategory=null))}
   if(d.mode=="recurring")Choice("Tipo",d.kind,listOf("expense" to "Despesa","income" to "Receita"),enabled){change(d.copy(kind=it,category=categories.getValue(it).first(),subcategory=null))}
   OutlinedTextField(d.description,{change(d.copy(description=it.take(120)))},label={Text("Descrição")},enabled=enabled,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(d.amount,{change(d.copy(amount=it))},label={Text(if(d.mode=="installment")"Valor total (R$)" else "Valor mensal (R$)")},enabled=enabled,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
   OutlinedTextField(d.count,{change(d.copy(count=it.filter{c->c.isDigit()}.take(2)))},label={Text(if(d.mode=="installment")"Número de parcelas" else "Número de meses")},enabled=enabled,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
   Choice("Categoria",d.category,categoryNames(d.kind,catalog,d.category).map{it to it},enabled){change(d.copy(category=it,subcategory=null))}
   Choice("Subcategoria (opcional)",d.subcategory?:"",listOf("" to "Sem subcategoria")+subNames(d.kind,d.category,catalog,d.subcategory).map{it to it},enabled){change(d.copy(subcategory=it.ifBlank{null}))}
   Choice("Conta ou cartão",d.sourceId?:"",listOf("" to "Sem vínculo")+sources.filter{!it.archived}.map{it.id to it.name},enabled){change(d.copy(sourceId=it.takeIf{v->v.isNotEmpty()}))}
   if(eligible)Row(verticalAlignment=Alignment.CenterVertically){Checkbox(d.autoCycle,{change(d.copy(autoCycle=it))},enabled=enabled);Text("Calcular vencimentos pelo cartão")}
   if(automatic)Text(if(first==null||last==null)"Confira a data e quantidade." else "Primeira fatura: "+first+" · Última: "+last,style=MaterialTheme.typography.bodySmall)
   OutlinedTextField(d.date,{change(d.copy(date=it))},label={Text(if(automatic)"Data da compra (AAAA-MM-DD)" else "Primeira data (AAAA-MM-DD)")},enabled=enabled,modifier=Modifier.fillMaxWidth())
   if(preview.isNotBlank())Text(preview,fontWeight=FontWeight.Bold)
   if(invalid.isNotBlank()||error.isNotBlank())Text(invalid.ifBlank{error},color=MaterialTheme.colorScheme.error)
  }
 },confirmButton={TextButton(enabled=!busy,onClick={try{require(d.description.isNotBlank());seriesPreview(d);require(java.time.LocalDate.parse(d.date).year in 1900..2100);require(!automatic||(first!=null&&last!=null));invalid="";save()}catch(_:Exception){invalid="Confira descrição, valor, quantidade e data."}}){Text(if(busy)"Registrando…" else if(pending)"Tentar novamente" else "Criar")}},dismissButton={TextButton(onClick={dismiss()},enabled=!busy){Text("Fechar")}})
 if(confirmClose)AlertDialog(onDismissRequest={confirmClose=false},title={Text("Confira o extrato")},text={Text("A solicitação pode ter sido registrada. Confira os meses envolvidos antes de criar outra série.")},confirmButton={TextButton(onClick={confirmClose=false;close()}){Text("Fechar mesmo assim")}},dismissButton={TextButton(onClick={confirmClose=false}){Text("Voltar")}})
}

@Composable private fun ProjectionPanel(s:Session,month:YearMonth,revision:Int){
 var period by remember{mutableStateOf("6")}
 var retry by remember{mutableIntStateOf(0)}
 var rows by remember(month,period,retry,revision){mutableStateOf<List<ProjectionMonth>?>(null)}
 var failed by remember(month,period,retry,revision){mutableStateOf(false)}
 LaunchedEffect(s.userId,month,period,retry,revision){
  try{rows=Api.projection(s,month,period.toInt())}
  catch(e:CancellationException){throw e}
  catch(e:Exception){failed=true}
 }
 Text("Projeção financeira",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
 Text("Apenas lançamentos cadastrados. Meses sem registros não significam ausência de despesas. O acumulado não é saldo bancário.",style=MaterialTheme.typography.bodySmall)
 Choice("Horizonte",period,listOf("3" to "3 meses","6" to "6 meses","12" to "12 meses")){period=it}
 val data=rows
 when{
  failed->{Text("Não foi possível carregar a projeção.",color=MaterialTheme.colorScheme.error);TextButton(onClick={retry++}){Text("Tentar novamente")}}
  data==null->LinearProgressIndicator(Modifier.fillMaxWidth())
  else->{
   Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
     Text("Resultado acumulado",style=MaterialTheme.typography.labelLarge)
     val total=data.sumOf{it.projected}
     Text(money(total),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=if(total>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
     Text("Receitas: "+money(data.sumOf{it.income})+" · Despesas: "+money(data.sumOf{it.expense}),style=MaterialTheme.typography.bodySmall)
     Text("Meses com resultado negativo: "+data.count{it.projected<0})
    }
   }
   data.forEach{r->
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
     Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
       Text(r.month.format(DateTimeFormatter.ofPattern("MM/yyyy")),fontWeight=FontWeight.SemiBold)
       Text(if(r.entries==0)"Sem registros" else money(r.projected),color=if(r.projected<0)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
      }
      Text("Receitas: "+money(r.income)+" · Despesas: "+money(r.expense),style=MaterialTheme.typography.bodySmall)
      Text("Realizado: "+money(r.realized)+" · Acumulado: "+money(r.cumulative),style=MaterialTheme.typography.bodySmall)
     }
    }
   }
  }
 }
}

@Composable private fun PlanningPanel(s:Session,month:YearMonth,revision:Int,catalog:CategoryCatalog,onChanged:()->Unit){
 val scope=rememberCoroutineScope()
 var reload by remember{mutableIntStateOf(0)}
 var data by remember(month,revision,reload){mutableStateOf<Planning?>(null)}
 var loadError by remember(month,revision,reload){mutableStateOf(false)}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 var category by remember{mutableStateOf("Alimentação")}
 var limit by remember{mutableStateOf("")}
 var goalName by remember{mutableStateOf("")}
 var target by remember{mutableStateOf("")}
 var due by remember{mutableStateOf("")}
 var createId by remember{mutableStateOf(java.util.UUID.randomUUID().toString())}
 var createPending by remember{mutableStateOf(false)}
 var editGoal by remember{mutableStateOf<SavingsGoal?>(null)}
 var historyGoal by remember{mutableStateOf<SavingsGoal?>(null)}
 var editContribution by remember{mutableStateOf<org.json.JSONObject?>(null)}
 var contributionNote by remember{mutableStateOf("")}
 var goal by remember{mutableStateOf<SavingsGoal?>(null)}
 var contribution by remember{mutableStateOf("")}
 var contributionId by remember{mutableStateOf(java.util.UUID.randomUUID().toString())}
 var contributionDate by remember{mutableStateOf(java.time.LocalDate.now().toString())}
 var contributionPending by remember{mutableStateOf(false)}
 var deleteGoal by remember{mutableStateOf<SavingsGoal?>(null)}
 var deleteBudget by remember{mutableStateOf<Budget?>(null)}
 LaunchedEffect(s.userId,month,revision,reload){
  try{data=Api.planning(s,month)}catch(e:CancellationException){throw e}catch(_:Exception){loadError=true}
 }
 fun act(block:suspend ()->Unit){
  if(busy)return
  scope.launch{
   busy=true;error=""
   try{block();reload++;onChanged()}catch(e:CancellationException){throw e}catch(_:Exception){error="Não foi possível confirmar. Confira os dados ou tente novamente."}finally{busy=false}
  }
 }
 Text("Orçamentos e metas",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
 Text("Limites por categoria no mês selecionado. As contribuições para metas não alteram o extrato.",style=MaterialTheme.typography.bodySmall)
 Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
   Text("Orçamento mensal",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
   Choice("Categoria",category,categoryNames("expense",catalog,category).map{it to it},!busy){category=it}
   OutlinedTextField(limit,{limit=it},label={Text("Limite mensal (R$)")},enabled=!busy,singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
   Button(enabled=!busy&&limit.isNotBlank(),onClick={act{Api.saveBudget(s,month,category,parseCents(limit));limit=""}},modifier=Modifier.fillMaxWidth()){Text("Salvar orçamento")}
  }
 }
 data?.budgets.orEmpty().forEach{b->
  val pct=b.committed.toDouble()/b.limit*100
  Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(b.category,fontWeight=FontWeight.SemiBold);Text(String.format(Locale.forLanguageTag("pt-BR"),"%.0f%%",pct))}
    LinearProgressIndicator(progress={(pct/100).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
    Text(money(b.committed)+" de "+money(b.limit)+" · Realizado: "+money(b.realized))
    Text(if(pct>100)"Orçamento ultrapassado" else if(pct>=80)"Atenção: próximo do limite" else "Dentro do orçamento",color=if(pct>=80)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    Text("Restante previsto: "+money(b.limit-b.committed))
    Row{TextButton(enabled=!busy,onClick={category=b.category;limit=java.math.BigDecimal.valueOf(b.limit,2).toPlainString().replace('.',',')}){Text("Editar")};TextButton(enabled=!busy,onClick={deleteBudget=b}){Text("Excluir")}}
   }
  }
 }
 Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
   Text(if(editGoal==null)"Nova meta financeira" else "Editar meta financeira",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
   OutlinedTextField(goalName,{goalName=it.take(80)},label={Text("Nome da meta")},enabled=!busy&&!createPending,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(target,{target=it},label={Text("Objetivo (R$)")},enabled=!busy&&!createPending,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
   OutlinedTextField(due,{due=it},label={Text("Prazo opcional (AAAA-MM-DD)")},enabled=!busy&&!createPending,modifier=Modifier.fillMaxWidth())
   Button(enabled=!busy&&goalName.isNotBlank()&&target.isNotBlank(),onClick={act{
    val cents=parseCents(target);val date=due.takeIf{it.isNotBlank()};if(date!=null)java.time.LocalDate.parse(date)
    createPending=true;val editing=editGoal;if(editing==null)Api.createGoal(s,createId,goalName,cents,date) else Api.editGoal(s,editing.id,goalName,cents,date);editGoal=null;goalName="";target="";due="";createId=java.util.UUID.randomUUID().toString();createPending=false
   }},modifier=Modifier.fillMaxWidth()){Text(if(createPending)"Tentar novamente" else if(editGoal!=null)"Salvar meta" else "Criar meta")}
   if(editGoal!=null)TextButton(enabled=!busy&&!createPending,onClick={editGoal=null;goalName="";target="";due=""}){Text("Cancelar edição")}
  }
 }
 data?.goals.orEmpty().forEach{g->
  val pct=g.saved.toDouble()/g.target*100
  Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),modifier=Modifier.fillMaxWidth()){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(g.name,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f));Text(String.format(Locale.forLanguageTag("pt-BR"),"%.0f%%",pct))}
    LinearProgressIndicator(progress={(pct/100).toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
    Text(money(g.saved)+" de "+money(g.target))
    Text(if(g.saved>=g.target)"Meta atingida" else "Faltam "+money(g.target-g.saved))
    g.due?.let{Text("Prazo: "+it.split("-").reversed().joinToString("/"))}
    Button(enabled=!busy,onClick={contribution="";contributionNote="";editContribution=null;contributionPending=false;contributionId=java.util.UUID.randomUUID().toString();contributionDate=java.time.LocalDate.now().toString();goal=g;error=""},modifier=Modifier.fillMaxWidth()){Text("Registrar contribuição")}
    TextButton(enabled=!busy,onClick={historyGoal=g}){Text("Ver histórico")}
    TextButton(enabled=!busy&&!createPending,onClick={editGoal=g;goalName=g.name;target=java.math.BigDecimal.valueOf(g.target,2).toPlainString().replace('.',',');due=g.due?:""}){Text("Editar meta")}
    TextButton(enabled=!busy,onClick={deleteGoal=g}){Text("Excluir meta")}
   }
  }
 }
 if(data==null&&!loadError)LinearProgressIndicator(Modifier.fillMaxWidth())
 if(loadError){Text("Falha ao consultar planejamento.");TextButton(enabled=!busy,onClick={reload++}){Text("Tentar novamente")}}
 if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
 goal?.let{g->AlertDialog(onDismissRequest={if(!busy&&!contributionPending)goal=null},title={Text((if(editContribution==null)"Contribuição: " else "Corrigir contribuição: ")+g.name)},text={Column{
  Text("Registre um valor já reservado. Não movimenta dinheiro nem altera despesas.")
  OutlinedTextField(contribution,{contribution=it},label={Text("Valor (R$)")},enabled=!busy&&!contributionPending,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
  OutlinedTextField(contributionDate,{contributionDate=it},label={Text("Data (AAAA-MM-DD)")},enabled=!busy&&!contributionPending,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(contributionNote,{contributionNote=it.take(160)},label={Text("Observação opcional")},enabled=!busy&&!contributionPending,modifier=Modifier.fillMaxWidth())
  if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(enabled=!busy&&contribution.isNotBlank(),onClick={act{val cents=parseCents(contribution);require(java.time.LocalDate.parse(contributionDate)<=java.time.LocalDate.now());contributionPending=true;val row=editContribution;if(row==null)Api.contribute(s,contributionId,g.id,cents,contributionDate,contributionNote) else Api.editContribution(s,row.getString("id"),g.id,cents,contributionDate,contributionNote);goal=null;editContribution=null;contributionPending=false}}){Text(if(contributionPending)"Tentar novamente" else "Registrar")}},dismissButton={TextButton(enabled=!busy&&!contributionPending,onClick={goal=null}){Text("Cancelar")}})}
 historyGoal?.let{g->GoalHistoryDialog(s,g,revision+reload,{historyGoal=null},{row->historyGoal=null;goal=g;editContribution=row;contributionPending=false;contribution=java.math.BigDecimal.valueOf(row.getLong("amount_cents"),2).toPlainString().replace('.',',');contributionDate=row.getString("occurred_on");contributionNote=row.getString("note");error=""},{reload++;onChanged()})}
 deleteGoal?.let{g->AlertDialog(onDismissRequest={if(!busy)deleteGoal=null},title={Text("Excluir meta?")},text={Text("Exclui a meta e suas contribuições, sem alterar o extrato.")},confirmButton={TextButton(enabled=!busy,onClick={act{Api.deleteGoal(s,g.id);deleteGoal=null;if(historyGoal?.id==g.id)historyGoal=null;if(editGoal?.id==g.id){editGoal=null;goalName="";target="";due=""}}}){Text("Excluir")}},dismissButton={TextButton(enabled=!busy,onClick={deleteGoal=null}){Text("Cancelar")}})}
 deleteBudget?.let{b->AlertDialog(onDismissRequest={if(!busy)deleteBudget=null},title={Text("Excluir orçamento?")},text={Text("Exclui o limite da categoria sem alterar despesas.")},confirmButton={TextButton(enabled=!busy,onClick={act{Api.deleteBudget(s,month,b.category);deleteBudget=null}}){Text("Excluir")}},dismissButton={TextButton(enabled=!busy,onClick={deleteBudget=null}){Text("Cancelar")}})}
}

@Composable private fun AccountPositionPanel(s:Session,revision:Int){
 val scope=rememberCoroutineScope()
 var date by remember{mutableStateOf(java.time.LocalDate.now().toString())}
 var dateDraft by remember{mutableStateOf(date)}
 var reload by remember{mutableIntStateOf(0)}
 var data by remember(date,revision,reload){mutableStateOf<AccountPosition?>(null)}
 var failed by remember(date,revision,reload){mutableStateOf(false)}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 var opening by remember{mutableStateOf<AccountBalance?>(null)}
 var openingDate by remember{mutableStateOf("")}
 var openingValue by remember{mutableStateOf("")}
 var from by remember{mutableStateOf("")}
 var to by remember{mutableStateOf("")}
 var amount by remember{mutableStateOf("")}
 var transferDate by remember{mutableStateOf(java.time.LocalDate.now().toString())}
 var description by remember{mutableStateOf("")}
 var transferId by remember{mutableStateOf(java.util.UUID.randomUUID().toString())}
 var pending by remember{mutableStateOf(false)}
 var remove by remember{mutableStateOf<AccountTransfer?>(null)}
 LaunchedEffect(s.userId,date,revision,reload){
  try{data=Api.accountPosition(s,date)}catch(e:CancellationException){throw e}catch(_:Exception){failed=true}
 }
 fun act(block:suspend ()->Unit){
  if(busy)return
  scope.launch{
   busy=true;error=""
   try{block();reload++}catch(e:CancellationException){throw e}catch(_:Exception){error="Não foi possível concluir. Confira os dados e tente novamente."}finally{busy=false}
  }
 }
 val a=data
 val accounts=a?.accounts.orEmpty()
 val active=accounts.filter{!it.archived&&it.openingDate!=null}
 Text("Saldos e transferências",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
 Text("Saldo inicial + lançamentos realizados vinculados à conta + transferências. Não é saldo bancário consultado. Novos pagamentos vinculados debitam a conta na data informada. Quitações anteriores sem vínculo não são recalculadas.",style=MaterialTheme.typography.bodySmall)
 OutlinedTextField(dateDraft,{dateDraft=it},label={Text("Posição em (AAAA-MM-DD)")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
 TextButton(enabled=!busy,onClick={val d=runCatching{java.time.LocalDate.parse(dateDraft)}.getOrNull();if(d==null||d>java.time.LocalDate.now()){error="Informe uma data válida até hoje."}else{date=d.toString();reload++;error=""}}){Text("Consultar saldo")}
 if(failed){Text("Falha ao consultar os saldos.");TextButton(onClick={reload++}){Text("Tentar novamente")}}
 else if(a==null)LinearProgressIndicator(Modifier.fillMaxWidth())
 else {
  Card(Modifier.fillMaxWidth()){
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Text("Saldo consolidado registrado",style=MaterialTheme.typography.labelLarge)
    Text(if(a.configured==0)"Sem saldo configurado" else money(a.total),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(a.configured.toString()+" de "+accounts.size+" contas com saldo calculável (inclui arquivadas).",style=MaterialTheme.typography.bodySmall)
   }
  }
  accounts.forEach{acc->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
   Text(acc.name+if(acc.archived)" · Arquivada" else "",fontWeight=FontWeight.Bold)
   Text(acc.balance?.let{money(it)}?:"Sem saldo na data",style=MaterialTheme.typography.titleLarge)
   Text(if(acc.openingDate!=null)"Saldo inicial: "+money(acc.openingCents?:0)+" em "+acc.openingDate else "Configure a data-base e o saldo inicial.",style=MaterialTheme.typography.bodySmall)
   TextButton(enabled=!busy,onClick={opening=acc;openingDate=acc.openingDate?:java.time.LocalDate.now().toString();openingValue=java.math.BigDecimal.valueOf(acc.openingCents?:0,2).toPlainString().replace('.',',');error=""}){Text(if(acc.openingDate==null)"Definir saldo inicial" else "Corrigir saldo inicial")}
  }}}
  if(accounts.isEmpty())Text("Cadastre uma conta bancária ou dinheiro abaixo.")
 }
 Card(Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Transferência entre contas",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
   Text("Registre uma transferência já realizada. Não altera receitas ou despesas.",style=MaterialTheme.typography.bodySmall)
   val canEdit=!busy&&!pending
   Choice("Origem",from,listOf("" to "Selecione")+active.map{it.id to it.name},canEdit){from=it;if(from==to)to=""}
   Choice("Destino",to,listOf("" to "Selecione")+active.filter{it.id!=from}.map{it.id to it.name},canEdit){to=it}
   OutlinedTextField(amount,{amount=it},label={Text("Valor (R$)")},enabled=canEdit,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
   OutlinedTextField(transferDate,{transferDate=it},label={Text("Data realizada (AAAA-MM-DD)")},enabled=canEdit,modifier=Modifier.fillMaxWidth())
   OutlinedTextField(description,{description=it.take(120)},label={Text("Descrição opcional")},enabled=canEdit,modifier=Modifier.fillMaxWidth())
   Button(enabled=!busy&&(pending||active.size>=2&&from.isNotBlank()&&to.isNotBlank()&&amount.isNotBlank()),onClick={act{
    val cents=parseCents(amount);val d=java.time.LocalDate.parse(transferDate)
    if(!pending){val a1=active.first{it.id==from};val a2=active.first{it.id==to};require(from!=to&&d<=java.time.LocalDate.now()&&d>=java.time.LocalDate.parse(a1.openingDate!!)&&d>=java.time.LocalDate.parse(a2.openingDate!!))}
    pending=true;Api.transfer(s,transferId,from,to,d.toString(),cents,description.trim());pending=false;transferId=java.util.UUID.randomUUID().toString();amount="";description="";if(d.toString()>date){date=d.toString();dateDraft=date}
   }},modifier=Modifier.fillMaxWidth()){Text(if(pending)"Tentar novamente" else "Registrar transferência")}
   if(active.size<2&&!pending)Text("Configure pelo menos duas contas ativas.")
   if(pending)Text("A confirmação pode ter falhado. Repita a mesma solicitação para evitar duplicidade.",style=MaterialTheme.typography.bodySmall)
  }
 }
 Text("Transferências registradas",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
 Text("Até 100 registros mais recentes até a data escolhida.",style=MaterialTheme.typography.bodySmall)
 a?.transfers.orEmpty().forEach{t->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
  Text(t.fromName+" → "+t.toName,fontWeight=FontWeight.SemiBold);Text(money(t.amount)+" · "+t.date)
  if(t.description.isNotBlank())Text(t.description)
  TextButton(enabled=!busy&&!pending,onClick={remove=t}){Text("Excluir registro")}
 }}}
 if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
 opening?.let{acc->AlertDialog(onDismissRequest={if(!busy)opening=null},title={Text("Saldo inicial: "+acc.name)},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("Saldo antes dos lançamentos da data-base. A data fica fixa; corrigir o valor recalcula o histórico.",style=MaterialTheme.typography.bodySmall)
  OutlinedTextField(openingDate,{openingDate=it},label={Text("Data-base (AAAA-MM-DD)")},enabled=!busy&&acc.openingDate==null,modifier=Modifier.fillMaxWidth())
  OutlinedTextField(openingValue,{openingValue=it},label={Text("Saldo (R$; aceita negativo)")},enabled=!busy,modifier=Modifier.fillMaxWidth())
  if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(enabled=!busy,onClick={act{Api.saveOpening(s,acc,openingDate,signedCents(openingValue));opening=null}}){Text("Salvar")}},dismissButton={TextButton(enabled=!busy,onClick={opening=null}){Text("Cancelar")}})}
 remove?.let{t->AlertDialog(onDismissRequest={if(!busy)remove=null},title={Text("Excluir transferência?")},text={Text("Remove o registro e recalcula os saldos das duas contas.")},confirmButton={TextButton(enabled=!busy,onClick={act{Api.deleteTransfer(s,t.id);remove=null}}){Text("Excluir")}},dismissButton={TextButton(enabled=!busy,onClick={remove=null}){Text("Cancelar")}})}
}
