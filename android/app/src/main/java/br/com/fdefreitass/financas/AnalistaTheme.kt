package br.com.fdefreitass.financas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val light=lightColorScheme(primary=Color(0xFF2B5C99),onPrimary=Color.White,primaryContainer=Color(0xFFDCEBFF),onPrimaryContainer=Color(0xFF142947),secondary=Color(0xFF526C9C),secondaryContainer=Color(0xFFE0EBF8),onSecondaryContainer=Color(0xFF18365F),background=Color(0xFFEDF3FA),onBackground=Color(0xFF142947),surface=Color(0xFFFBFDFF),onSurface=Color(0xFF142947),surfaceVariant=Color(0xFFE8F0FA),onSurfaceVariant=Color(0xFF526784),outline=Color(0xFFA9BCD2),outlineVariant=Color(0xFFDCE6F2),error=Color(0xFFAC3846))
private val dark=darkColorScheme(primary=Color(0xFFA9C9F8),onPrimary=Color(0xFF152E50),primaryContainer=Color(0xFF244D83),onPrimaryContainer=Color(0xFFF0F6FF),secondary=Color(0xFFB4C9E8),secondaryContainer=Color(0xFF2B4564),onSecondaryContainer=Color(0xFFE6F0FF),background=Color(0xFF101B2C),onBackground=Color(0xFFEDF4FF),surface=Color(0xFF1A293E),onSurface=Color(0xFFEDF4FF),surfaceVariant=Color(0xFF22354E),onSurfaceVariant=Color(0xFFA7BDD8),outline=Color(0xFF6F86A5),outlineVariant=Color(0xFF344A65),error=Color(0xFFFF9CA4))
private val geist=FontFamily(Font(R.font.geist_regular,FontWeight.Normal),Font(R.font.geist_semibold,FontWeight.SemiBold),Font(R.font.geist_bold,FontWeight.Bold))
private val base=Typography()
private val typography=base.copy(
displayLarge=base.displayLarge.copy(fontFamily=geist),
displayMedium=base.displayMedium.copy(fontFamily=geist),
displaySmall=base.displaySmall.copy(fontFamily=geist),
headlineLarge=base.headlineLarge.copy(fontFamily=geist,fontWeight=FontWeight.Bold,letterSpacing=(-1.3).sp),
headlineMedium=base.headlineMedium.copy(fontFamily=geist,fontWeight=FontWeight.Bold,letterSpacing=(-0.9).sp),
headlineSmall=base.headlineSmall.copy(fontFamily=geist,fontWeight=FontWeight.SemiBold,letterSpacing=(-0.5).sp),
titleLarge=base.titleLarge.copy(fontFamily=geist,fontWeight=FontWeight.SemiBold),
titleMedium=base.titleMedium.copy(fontFamily=geist,fontWeight=FontWeight.SemiBold),
titleSmall=base.titleSmall.copy(fontFamily=geist,fontWeight=FontWeight.SemiBold),
bodyLarge=base.bodyLarge.copy(fontFamily=geist),
bodyMedium=base.bodyMedium.copy(fontFamily=geist),
bodySmall=base.bodySmall.copy(fontFamily=geist),
labelLarge=base.labelLarge.copy(fontFamily=geist,fontWeight=FontWeight.SemiBold),
labelMedium=base.labelMedium.copy(fontFamily=geist),
labelSmall=base.labelSmall.copy(fontFamily=geist)
)
@Composable fun AnalistaTheme(isDark:Boolean,content:@Composable ()->Unit){
 MaterialTheme(colorScheme=if(isDark)dark else light,typography=typography,shapes=Shapes(extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(12.dp),medium=RoundedCornerShape(16.dp),large=RoundedCornerShape(22.dp),extraLarge=RoundedCornerShape(28.dp)),content=content)
}
@Composable fun AnalistaIcon(name:String,modifier:Modifier=Modifier.size(22.dp),color:Color=LocalContentColor.current){
 Canvas(modifier){
  scale(size.width/24f,size.height/24f,pivot=Offset.Zero){
   fun line(x:Float,y:Float,x2:Float,y2:Float)=drawLine(color,Offset(x,y),Offset(x2,y2),strokeWidth=1.7f,cap=StrokeCap.Round)
   fun path(vararg p:Pair<Float,Float>){val q=Path();p.forEachIndexed{i,a->if(i==0)q.moveTo(a.first,a.second)else q.lineTo(a.first,a.second)};drawPath(q,color,style=Stroke(1.7f,cap=StrokeCap.Round))}
   when(name){
    "brand"->{path(4f to 21f,12f to 3f,20f to 21f);line(8f,15f,16f,15f)}
    "home"->{path(3f to 10f,12f to 3f,21f to 10f,21f to 21f,3f to 21f,3f to 10f);path(9f to 21f,9f to 13f,15f to 13f,15f to 21f)}
    "list"->{line(4f,6f,20f,6f);line(4f,12f,20f,12f);line(4f,18f,16f,18f)}
    "wallet"->{path(3f to 5f,20f to 5f,20f to 20f,3f to 20f,3f to 5f);path(20f to 10f,14f to 10f,14f to 15f,20f to 15f)}
    "chart"->{line(5f,20f,5f,12f);line(12f,20f,12f,4f);line(19f,20f,19f,9f)}
    "file"->{path(6f to 3f,14f to 3f,20f to 9f,20f to 21f,6f to 21f,6f to 3f);path(14f to 3f,14f to 9f,20f to 9f);line(9f,13f,17f,13f);line(9f,17f,17f,17f)}
    "bell"->{path(4f to 18f,6f to 14f,6f to 8f,9f to 4f,15f to 4f,18f to 8f,18f to 14f,20f to 18f,4f to 18f);line(10f,21f,14f,21f)}
    "plus"->{line(12f,5f,12f,19f);line(5f,12f,19f,12f)}
    "minus"->line(5f,12f,19f,12f)
    "income"->{line(18f,6f,6f,18f);path(6f to 8f,6f to 18f,16f to 18f)}
    "expense"->{line(6f,18f,18f,6f);path(8f to 6f,18f to 6f,18f to 16f)}
    "eye"->{val p=Path().apply{moveTo(2f,12f);quadraticBezierTo(12f,-1f,22f,12f);quadraticBezierTo(12f,25f,2f,12f)};drawPath(p,color,style=Stroke(1.7f));drawCircle(color,3f,Offset(12f,12f),style=Stroke(1.7f))}
    "settings"->{drawCircle(color,5f,Offset(12f,12f),style=Stroke(1.7f));line(12f,2f,12f,5f);line(12f,19f,12f,22f);line(2f,12f,5f,12f);line(19f,12f,22f,12f);line(5f,5f,7f,7f);line(17f,17f,19f,19f);line(19f,5f,17f,7f);line(7f,17f,5f,19f)}
    "sun"->{drawCircle(color,4f,Offset(12f,12f),style=Stroke(1.7f));line(12f,2f,12f,5f);line(12f,19f,12f,22f);line(2f,12f,5f,12f);line(19f,12f,22f,12f);line(5f,5f,7f,7f);line(17f,17f,19f,19f);line(19f,5f,17f,7f);line(7f,17f,5f,19f)}
    "logout"->{path(10f to 4f,4f to 4f,4f to 20f,10f to 20f);line(8f,12f,21f,12f);path(17f to 8f,21f to 12f,17f to 16f)}
    "refresh"->{drawArc(color,35f,300f,false,topLeft=Offset(4f,4f),size=Size(16f,16f),style=Stroke(1.7f,cap=StrokeCap.Round));path(20f to 3f,20f to 10f,13f to 10f)}
    else->{line(5f,12f,19f,12f);path(14f to 7f,19f to 12f,14f to 17f)}
   }
  }
 }
}
@Composable fun AnalistaBrand(){
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
  Image(painterResource(R.drawable.meu_analista),contentDescription=null,modifier=Modifier.size(34.dp))
  Column(verticalArrangement=Arrangement.spacedBy(0.dp)){
   Text("MEU",style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold,lineHeight=15.sp)
   Text("ANALISTA",style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,lineHeight=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
  }
 }
}
