# Flow Tube — versão fonte com splash personalizada

A tela inicial exibe **FLOW TUBE**, a logo personalizada e **Dev. Du Boxe TV** até o carregamento terminar (até 8 segundos). Não há checagem nem instalação automática de atualizações neste protótipo.

**Importante:** este projeto é um protótipo WebView, NÃO possui as mesmas funções do TizenTube Cobalt e NÃO é um APK pronto. A compatibilidade da reprodução e do login precisa ser validada em Android TV real.

Para compilar: use Android Studio com SDK 35 e Gradle 8.9, ou envie este projeto para um repositório GitHub e execute o workflow em Actions; o artefato criado será `Flow-Tube-debug-APK`, se o build concluir sem erros. A compilação não foi executada neste ambiente por falta do Android SDK e do Gradle.

# Flow Tube — protótipo Android TV 0.1.0

Projeto próprio de aplicativo para Android TV, usando Java e WebView, com **nome Flow Tube**, **ícone e banner personalizados**, navegação com controle remoto e **sem código de atualização automática**. Package ID: `br.com.duboxetv.flowtube`.

## O que está pronto no código

- Manifesto Android TV (Leanback), ícone, banner, tela cheia, orientação horizontal.
- Carregamento experimental de `https://www.youtube.com/tv` e teclado/controle remoto nativo do Android.
- Reprodução HTML5 quando suportada pelo WebView do dispositivo; detecção de falhas e botão de tentar novamente.
- Não contém permissões para instalação de outros APKs, download ou atualizador interno.
- Workflow do GitHub Actions que tenta gerar `app-debug.apk` ao publicar este projeto num repositório GitHub.

## Limitações importantes

**Este código não implementa as mesmas funções do TizenTube Cobalt.** O TizenTube usa o runtime Cobalt e userscripts específicos; um WebView simples não garante funcionamento de YouTube TV, login Google, SponsorBlock, remoção de anúncios, DeArrow ou compatibilidade de codecs. A página pode rejeitar o cliente ou deixar de funcionar. Essas funcionalidades exigem uma implementação distinta e testes reais. Não foi compilado nem testado neste ambiente; a presença do código não garante APK funcional.

## Compilação

1. Instalar Android Studio atual com Android SDK 35 e JDK 17.
2. Abrir esta pasta no Android Studio; sincronizar Gradle (Android Gradle Plugin 8.7.3).
3. Menu **Build → Build APK(s)** ou executar `gradle assembleDebug` (Gradle 8.9).
4. Localizar `app/build/outputs/apk/debug/app-debug.apk`.
5. Instalar numa Android TV de teste e validar interface, vídeos, autenticação e botões do controle.

Alternativamente, criar um repositório GitHub com o conteúdo desta pasta e abrir **Actions → Build Flow Tube APK → Run workflow**. O APK de depuração ficará nos artefatos da execução se o build passar. Não publique a build debug como produto final.

## Créditos e diferenciação

Esta implementação de teste é própria e não contém bibliotecas do TizenTube. O projeto que inspirou a pesquisa de requisitos é https://github.com/reisxd/TizenTubeCobalt (BSD-3-Clause); sua implementação com Cobalt é distinta deste protótipo.
