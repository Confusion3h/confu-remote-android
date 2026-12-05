# Confu Remote per Android

Companion nativo, in Java e senza librerie a runtime. Il pulsante **Accendi il PC** invia **dal telefono sulla sua rete Wi-Fi** un magic packet UDP al MAC Ethernet configurato. Non ci sono relay, account, port forwarding o servizi online aggiuntivi per il risveglio. Il PC spento non esegue app o server: risponde la scheda Ethernet se BIOS/UEFI, firmware e alimentazione lo consentono.

1. Sul PC attiva Wake-on-LAN nel BIOS/UEFI e nella configurazione della scheda di rete; lascia il PC collegato alla corrente e via Ethernet al router.
2. Collega il telefono al Wi-Fi normale della stessa rete del PC. Una rete ospiti o l’isolamento dei dispositivi del Wi-Fi possono impedire il broadcast.
3. Apri **Confu Remote**, inserisci il **MAC Ethernet** del PC e scegli **Accendi il PC**. Lascia il broadcast predefinito `255.255.255.255` oppure inserisci quello della tua sottorete IPv4. L’app accetta gli indirizzi di broadcast della sottorete Wi-Fi corrente e non passa ai dati mobili.
4. Ad avvio avvenuto, puoi aprire dal browser la **Console AI** al suo URL HTTPS privato. Non inserire credenziali nell’URL. L’app Android non gestisce i token della console.

**Pacchetto inviato** non conferma che il computer si sia acceso. L’avvio da spento dipende dal modello del PC e dalle impostazioni di rete. Questa preview non risveglia il PC da fuori dalla rete locale. MAC, broadcast e URL sono salvati nelle preferenze locali dell’app, senza backup.

## APK preview

Configurazione Android: 7.0+ (API 24), target API 35. L’APK è firmato con una chiave di anteprima, non pubblicato sul Play Store e non adatto alla distribuzione come release. Installa soltanto il file di cui conosci la provenienza. Android potrebbe chiedere di autorizzare il browser o app File a installare la preview. Con ADB collegato via USB, puoi invece usare:

```sh
adb install Confu-Remote-Android-preview.apk
```

Con Android SDK Platform 35, build-tools 35, JDK, `bash` e `zip`:

```sh
export ANDROID_HOME=/percorso/android-sdk
./build-preview.sh
```

L’APK appare in `build/Confu-Remote-Android-preview.apk`. `CONFU_ANDROID_BUILD_DIR` può indicare un'altra cartella; `ECJ_JAR` è il compilatore alternativo quando non c’è `javac`. Conserva la stessa chiave di preview se vuoi aggiornare un’installazione già esistente; non distribuirla insieme all’APK.

Test JVM del pacchetto, del broadcast e dell’invio UDP in loopback:

```sh
mkdir -p build/test
javac -d build/test src/main/java/it/confu/remote/WakePacket.java tests/WakePacketTest.java
java -cp build/test it.confu.remote.WakePacketTest
```

## Sorgenti e licenza

[Confu OS](https://github.com/Confusion3h/confu-os) è il progetto per il PC. Questo progetto è distribuito con [licenza GPL-3.0](LICENSE).
