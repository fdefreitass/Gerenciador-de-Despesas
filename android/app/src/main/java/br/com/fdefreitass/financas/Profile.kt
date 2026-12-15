package br.com.fdefreitass.financas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class UserProfile(val name:String="",val color:String="blue")
val profileColors=linkedMapOf("blue" to Color(0xFF2B5C99),"teal" to Color(0xFF287B73),"violet" to Color(0xFF7255A6),"slate" to Color(0xFF526784),"amber" to Color(0xFF96601E),"rose" to Color(0xFFA94D6D))
private val colorLabels=mapOf("blue" to "Azul","teal" to "Verde","violet" to "Violeta","slate" to "Cinza","amber" to "Âmbar","rose" to "Rosa")
fun profileInitials(name:String)=name.trim().split(Regex("\\s+")).filter{it.isNotBlank()}.take(2).joinToString(""){it.take(1).uppercase()}.ifBlank{"MA"}
fun profileGreeting(name:String)=name.trim().split(Regex("\\s+")).firstOrNull()?.takeIf{it.isNotBlank()}?.let{"Olá, "+it+"!"}?:"Olá, boas-vindas."

@Composable fun ProfileAvatar(profile:UserProfile,size:Int=36){
 Box(Modifier.size(size.dp).background(profileColors[profile.color]?:profileColors.getValue("blue"),CircleShape),contentAlignment=Alignment.Center){
  Text(profileInitials(profile.name),color=Color.White,fontWeight=FontWeight.Bold,fontSize=(size*.34).sp,maxLines=1)
 }
}
@Composable fun ProfileDialog(s:Session,profile:UserProfile,onSaved:(UserProfile)->Unit,onClose:()->Unit){
 val scope=rememberCoroutineScope()
 var name by remember{mutableStateOf(profile.name)}
 var color by remember{mutableStateOf(profile.color)}
 var email by remember{mutableStateOf("")}
 var busy by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf("")}
 LaunchedEffect(s.userId){try{email=Api.profileEmail(s)}catch(e:CancellationException){throw e}catch(_:Exception){email="E-mail indisponível"}}
 AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Meu perfil")},text={
  Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
    ProfileAvatar(UserProfile(name,color),80)
    Text(name.trim().ifBlank{"Meu Analista"},style=MaterialTheme.typography.titleLarge)
    if(email.isNotBlank())Text(email,style=MaterialTheme.typography.bodySmall)
   }
   OutlinedTextField(name,{name=it.take(80)},label={Text("Nome de exibição")},enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth())
   Text("Cor do avatar",style=MaterialTheme.typography.labelMedium)
   profileColors.keys.chunked(3).forEach{group->
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
     group.forEach{k->FilterChip(selected=color==k,onClick={color=k},enabled=!busy,label={Text(colorLabels.getValue(k))},leadingIcon={Box(Modifier.size(14.dp).background(profileColors.getValue(k),CircleShape))})}
    }
   }
   Text("Nome e avatar são sincronizados na sua conta. Seu e-mail de acesso não é alterado nesta tela.",style=MaterialTheme.typography.bodySmall)
   if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
  }
 },confirmButton={TextButton(enabled=!busy,onClick={scope.launch{busy=true;error="";try{onSaved(Api.saveProfile(s,name,color));onClose()}catch(e:CancellationException){throw e}catch(_:Exception){error="Não foi possível salvar. Tente novamente."}finally{busy=false}}}){Text(if(busy)"Salvando…" else "Salvar perfil")}},dismissButton={TextButton(enabled=!busy,onClick=onClose){Text("Fechar")}})
}
