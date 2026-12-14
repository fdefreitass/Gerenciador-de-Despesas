package br.com.fdefreitass.financas
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionVault(context:Context){
 private val prefs=context.applicationContext.getSharedPreferences("session_v1",Context.MODE_PRIVATE)
 private val alias="financas_alpha_session_v1"
 private fun key():SecretKey {
  val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
  (ks.getKey(alias,null) as? SecretKey)?.let{return it}
  return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
   init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
  }.generateKey()
 }
 fun save(token:String){
  val c=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key())}
  val encrypted=c.doFinal(token.toByteArray(Charsets.UTF_8))
  check(prefs.edit().putString("iv",Base64.encodeToString(c.iv,Base64.NO_WRAP)).putString("token",Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())
 }
 fun read():String? {
  val value=prefs.getString("token",null)?:return null
  val iv=prefs.getString("iv",null)?:return null
  val c=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)))}
  return c.doFinal(Base64.decode(value,Base64.NO_WRAP)).toString(Charsets.UTF_8)
 }
 fun clear(){check(prefs.edit().clear().commit())}
}
