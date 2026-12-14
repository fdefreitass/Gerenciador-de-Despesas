package br.com.fdefreitass.financas

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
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
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  setContent { MaterialTheme(colorScheme=lightColorScheme(primary=Color(0xFF193D2B),background=Color(0xFFF6F7F4),surface=Color.White)){
   Surface(Modifier.fillMaxSize()){ App {startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://gerenciador-de-despesas.pages.dev")))} }
  }}
 }
}
@Composable private fun App(openWeb:()->Unit){
 var session by remember {mutableStateOf<Session?>(null)}
 val s=session
 if(s==null) Login(openWeb){session=it}
 else key(s.userId){Dashboard(s){session=null}}
}
@Composable private fun Login(openWeb:()->Unit,onLogin:(Session)->Unit){
 var email by remember{mutableStateOf("")};var password by remember{mutableStateOf("")}
 var busy by remember{mutableStateOf(false)};var error by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  Spacer(Modifier.height(36.dp)); Text("MINHAS FINANÇAS  •  ALPHA",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
  Text("Seu dinheiro, com clareza.",style=MaterialTheme.typography.headlineLarge)
  Text("Entre com a mesma conta da versão web.")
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
 Column{Text(label,style=MaterialTheme.typography.labelMedium);Box{
  OutlinedButton(onClick={expanded=true},enabled=enabled,modifier=Modifier.fillMaxWidth()){Text(values.firstOrNull{it.first==selected}?.second?:selected)}
  DropdownMenu(expanded,{expanded=false}){values.forEach{v->DropdownMenuItem(text={Text(v.second)},onClick={expanded=false;onChange(v.first)})}}
 }}
}
@Composable private fun Dashboard(s:Session,onLogout:()->Unit){
 var month by remember{mutableStateOf(YearMonth.now())}
 var data by remember{mutableStateOf<MonthData?>(null)}
 var draft by remember{mutableStateOf<Draft?>(null)}
 var deleting by remember{mutableStateOf<Entry?>(null)}
 var revision by remember{mutableIntStateOf(0)}
 var loading by remember{mutableStateOf(true)};var saving by remember{mutableStateOf(false)};var error by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 fun fail(e:Exception){if(e is ApiError&&e.status==401){onLogout()}else error="Não foi possível concluir. Confira a conexão e tente novamente."}
 LaunchedEffect(month,revision){loading=true;data=null;error="";try{data=Api.load(s,month)}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{loading=false}}
 val rows=data?.entries.orEmpty()
 Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("MINHAS FINANÇAS",style=MaterialTheme.typography.labelLarge);TextButton(onClick={scope.launch{try{Api.logout(s)}catch(e:CancellationException){throw e}catch(_:Exception){}finally{onLogout()}}},enabled=!saving){Text("Sair")}}
  Text("Suas finanças",style=MaterialTheme.typography.headlineLarge)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){OutlinedButton(onClick={month=month.minusMonths(1)},enabled=!saving){Text("‹")};Text(month.format(DateTimeFormatter.ofPattern("MM/yyyy",Locale.forLanguageTag("pt-BR"))));OutlinedButton(onClick={month=month.plusMonths(1)},enabled=!saving){Text("›")}}
  Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF193D2B),contentColor=Color.White),modifier=Modifier.fillMaxWidth()){
   Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text("Resultado previsto do mês");Text(if(data==null)"—" else money(result(rows)),style=MaterialTheme.typography.headlineMedium);Text("Realizado: "+if(data==null)"—" else money(result(rows,true)))}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   Card(Modifier.weight(1f)){Column(Modifier.padding(14.dp)){Text("Receitas");Text(if(data==null)"—" else money(rows.filter{it.kind=="income"}.sumOf{it.cents}))}}
   Card(Modifier.weight(1f)){Column(Modifier.padding(14.dp)){Text("Despesas");Text(if(data==null)"—" else money(rows.filter{it.kind=="expense"}.sumOf{it.cents}))}}
  }
  Button(onClick={draft=Draft(date=if(month==YearMonth.now())java.time.LocalDate.now().toString() else month.atDay(1).toString())},enabled=!saving&&!loading&&data!=null,modifier=Modifier.fillMaxWidth()){Text("+ Novo lançamento")}
  Text("Lançamentos do mês",style=MaterialTheme.typography.titleLarge)
  if(loading)CircularProgressIndicator()
  if(data!=null&&rows.isEmpty())Text("Nenhum lançamento neste mês.")
  rows.forEach{r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(r.description,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);Text((if(r.kind=="expense")"−" else "+")+money(r.cents))}
   Text(r.category+" · "+r.date+" · "+if(r.status=="planned")"Previsto" else "Realizado",style=MaterialTheme.typography.bodySmall)
   data?.sources?.find{it.id==r.sourceId}?.let{Text(it.name,style=MaterialTheme.typography.bodySmall)}
   Row{TextButton(onClick={draft=r.draft()},enabled=!saving){Text("Editar")};TextButton(onClick={deleting=r},enabled=!saving){Text("Excluir")}}
  }}}
  if(error.isNotBlank()){Text(error,color=MaterialTheme.colorScheme.error);TextButton(onClick={revision++}){Text("Atualizar")}}
  Text("Alpha · Sincronizado ao Supabase ao atualizar. Somente dados fictícios.",style=MaterialTheme.typography.bodySmall)
  TextButton(onClick={revision++},enabled=!saving&&!loading){Text("Atualizar dados")}
 }
 draft?.let{d->EntryDialog(d,data?.sources.orEmpty(),saving,{draft=it},{draft=null},{
  scope.launch{saving=true;error="";try{Api.save(s,d);draft=null;month=YearMonth.from(java.time.LocalDate.parse(d.date));revision++}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{saving=false}}
 },error)}
 deleting?.let{r->AlertDialog(onDismissRequest={if(!saving)deleting=null},title={Text("Excluir lançamento?")},text={Text(r.description)},confirmButton={TextButton(enabled=!saving,onClick={scope.launch{saving=true;try{Api.delete(s,r.id);deleting=null;revision++}catch(e:CancellationException){throw e}catch(e:Exception){fail(e)}finally{saving=false}}}){Text("Excluir")}},dismissButton={TextButton(onClick={deleting=null},enabled=!saving){Text("Cancelar")}})}
}
@Composable private fun EntryDialog(d:Draft,sources:List<Source>,busy:Boolean,change:(Draft)->Unit,close:()->Unit,save:()->Unit,error:String){
 var invalid by remember{mutableStateOf("")}
 AlertDialog(onDismissRequest={if(!busy)close()},title={Text(if(d.id==null)"Novo lançamento" else "Editar lançamento")},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
   Choice("Tipo",d.kind,listOf("expense" to "Despesa","income" to "Receita"),!busy){change(d.copy(kind=it,category=categories.getValue(it).first()))}
   OutlinedTextField(d.description,{change(d.copy(description=it.take(120)))},label={Text("Descrição")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
   OutlinedTextField(d.amount,{change(d.copy(amount=it))},label={Text("Valor (R$)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth(),enabled=!busy)
   Choice("Categoria",d.category,categories.getValue(d.kind).map{it to it},!busy){change(d.copy(category=it))}
   Choice("Conta ou cartão",d.sourceId?:"",listOf("" to "Sem vínculo")+sources.filter{!it.archived||it.id==d.sourceId}.map{it.id to it.name},!busy){change(d.copy(sourceId=it.takeIf{v->v.isNotEmpty()}))}
   Choice("Situação",d.status,listOf("settled" to "Realizado","planned" to "Previsto"),!busy){change(d.copy(status=it))}
   OutlinedTextField(d.date,{change(d.copy(date=it))},label={Text("Data (AAAA-MM-DD)")},modifier=Modifier.fillMaxWidth(),enabled=!busy)
   if(invalid.isNotBlank()||error.isNotBlank())Text(invalid.ifBlank{error},color=MaterialTheme.colorScheme.error)
  }
 },confirmButton={TextButton(enabled=!busy,onClick={try{require(d.description.isNotBlank());parseCents(d.amount);java.time.LocalDate.parse(d.date);invalid="";save()}catch(_:Exception){invalid="Confira descrição, valor e data."}}){Text(if(busy)"Salvando…" else "Salvar")}},dismissButton={TextButton(onClick=close,enabled=!busy){Text("Cancelar")}})
}
