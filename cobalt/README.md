# Flow Tube + Cobalt — experimento nativo (Android ARM64)

Esta pasta inicia **um novo motor nativo baseado no projeto Cobalt aberto da Google/YouTube**, sem importar arquivos do TizenTube. É uma experiência **separada** do Flow Tube Android WebView/Media3. A branch principal permanece intacta.

## Base confirmada

- Código-fonte: https://github.com/youtube/cobalt
- Revisão fixada: `5207ad9d43b575d5f7f8aa5ff3642b4345810d0d` (19 de dezembro de 2026).
- Sistema de build: Chromium **depot_tools + gclient + GN + Ninja**.
- Alvo Android: `cobalt/android:cobalt_apk`, configuração `android-arm64_qa`.
- Licenças do Cobalt e componentes de terceiros devem permanecer preservadas no produto derivado.

## Experimento de build no Linux

Este não é um projeto Gradle. Requer Linux, Android SDK/toolchains, JDK, depot_tools e recursos de máquina adequados para compilar Chromium/Cobalt (o checkout e os artefatos nativos podem consumir dezenas de GB). Para rodar:

```bash
# Na raiz do repositório Flow-Tube, após configurar depot_tools no PATH:
bash cobalt/build-android-arm64.sh --preflight
# Após instalar ferramentas e preparar Linux:
bash cobalt/build-android-arm64.sh
```

A verificação `--preflight` testa ferramentas, ambiente Linux e espaço disponível, mas **não** compila o motor. O workflow `Validate Flow Tube Cobalt experiment` verifica sintaxe do script; a compilação nativa real exige um runner muito mais robusto que nosso Gradle CI.

O script sincroniza um snapshot do Cobalt oficial, altera **somente** o pacote e rótulo experimental e tenta compilar o APK Cobalt Android ARM64, separado dos builds WebView da branch main. **Não executamos esse build nativo ainda; não há APK Cobalt validado.**

## Não concluído / não afirmar que existe

1. Integração da logo, banner, splash personalizada **Dev. Du Boxe TV** ao caminho de recursos GN da aplicação Cobalt.
2. Revisão da assinatura, app ID, serviços JNI, configuração de codecs e DRM, licenças de terceiros e requisitos de plataforma.
3. Auditoria de atualização automática: a arquitetura Cobalt/Evergreen pode atualizar componentes; ainda não se demonstrou que os fluxos são inteiramente desativados.
4. Reproduzir YouTube, login, controle remoto, estabilidade e serviços de terceiros **não foi testado** nesse APK experimental.
5. SponsorBlock, DeArrow e filtragem de anúncios **não fazem parte do Cobalt básico**. São recursos independentes do projeto TizenTube e teriam de ser implementados e mantidos separadamente.
6. Não substitua `app-debug.apk` do Flow Tube pelo produto dessa compilação antes de validar em TV Box real.

## Arquitetura do projeto

- `app/` — cliente Flow Tube próprio (Gradle Android) já testado, baseado em WebView e código Java.
- `cobalt/` — receita **experimental** para build da engine nativa em checkout separado. O executável Cobalt não é uma biblioteca AAR que se possa adicionar ao `app/build.gradle`.
- `cobalt-experimental-output/` — destino dos APKs gerados pelo build externo, caso ele conclua.

**Atenção:** o script apenas modifica o identificador e o nome experimentais. Ele não produz uma tela `Dev. Du Boxe TV` pronta; isso precisa ser implementado no sistema de recursos GN do Cobalt. Não aceitaremos um APK com marca incompleta como lançamento.

A implementação Cobalt final exigirá integrar identidade visual e inicialização do app na aplicação nativa GN/JNI, compilar e validar em dispositivos. A licença aberta permite modificações dentro das condições de cada componente, mas **não garante** que funcionalidades ou acessos ao YouTube continuarão disponíveis.
