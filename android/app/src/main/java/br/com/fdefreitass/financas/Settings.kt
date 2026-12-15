package br.com.fdefreitass.financas

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class DevicePrefs(val hideHome:Boolean=false,val startTab:Int=0,val alertDays:Int=7)
fun normalizedPrefs(p:DevicePrefs)=p.copy(startTab=p.startTab.takeIf{it in 0..4}?:0,alertDays=p.alertDays.takeIf{it in listOf(3,7,15)}?:7)
fun readDevicePrefs(storage:SharedPreferences,id:String):DevicePrefs=runCatching{
 normalizedPrefs(DevicePrefs(storage.getBoolean("$id:hide",false),storage.getInt("$id:tab",0),storage.getInt("$id:days",7)))
}.getOrDefault(DevicePrefs())
fun writeDevicePrefs(storage:SharedPreferences,id:String,p:DevicePrefs){
 val v=normalizedPrefs(p)
 storage.edit().putBoolean("$id:hide",v.hideHome).putInt("$id:tab",v.startTab).putInt("$id:days",v.alertDays).apply()
}
fun resolveTheme(theme:String,systemDark:Boolean)=theme=="dark"||(theme=="system"&&systemDark)
@Composable fun SettingsDialog(prefs:DevicePrefs,theme:String,onPrefs:(DevicePrefs)->Unit,onTheme:(String)->Unit,profileReady:Boolean,onProfile:()->Unit,onTour:()->Unit,onClose:()->Unit){
 AlertDialog(onDismissRequest=onClose,title={Text("Configurações")},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
   Text("Preferências salvas neste dispositivo. O perfil permanece sincronizado na conta.",style=MaterialTheme.typography.bodySmall)
   Text("Aparência",style=MaterialTheme.typography.titleMedium)
   listOf("light" to "Claro","dark" to "Escuro","system" to "Automático (sistema)").forEach{(k,label)->
    Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=theme==k,onClick={onTheme(k)});Text(label)}
   }
   HorizontalDivider()
   Text("Privacidade",style=MaterialTheme.typography.titleMedium)
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Ocultar valores da visão geral ao abrir",Modifier.weight(1f));Switch(checked=prefs.hideHome,onCheckedChange={onPrefs(prefs.copy(hideHome=it))})}
   Text("Não oculta extratos, relatórios ou outros módulos.",style=MaterialTheme.typography.bodySmall)
   HorizontalDivider()
   Text("Alertas",style=MaterialTheme.typography.titleMedium)
   Text("Antecedência dos vencimentos")
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(3,7,15).forEach{n->FilterChip(selected=prefs.alertDays==n,onClick={onPrefs(prefs.copy(alertDays=n))},label={Text("$n dias")},modifier=Modifier.weight(1f))}}
   Text("Avisos internos. Notificações do dispositivo ainda não estão disponíveis.",style=MaterialTheme.typography.bodySmall)
   HorizontalDivider()
   Text("Preferências financeiras",style=MaterialTheme.typography.titleMedium)
   Text("Tela inicial")
   listOf("Visão geral","Extrato","Contas e cartões","Planejamento","Relatórios").forEachIndexed{i,label->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=prefs.startTab==i,onClick={onPrefs(prefs.copy(startTab=i))});Text(label)}}
   Text("Aplica-se no próximo acesso. Não altera seus registros.",style=MaterialTheme.typography.bodySmall)
   HorizontalDivider()
   Text("Conta",style=MaterialTheme.typography.titleMedium)
   OutlinedButton(enabled=profileReady,onClick=onProfile,modifier=Modifier.fillMaxWidth()){Text("Meu perfil")}
   HorizontalDivider()
   Text("Sobre o Meu Analista",style=MaterialTheme.typography.titleMedium)
   Text("Alpha "+BuildConfig.VERSION_NAME+" · Ambiente de homologação",style=MaterialTheme.typography.bodySmall)
   OutlinedButton(onClick=onTour,modifier=Modifier.fillMaxWidth()){Text("Rever introdução")}
  }
 },confirmButton={TextButton(onClick=onClose){Text("Concluir")}})
}
