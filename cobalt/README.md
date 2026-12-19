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
bash cobalt/bootstrap-depot-tools.sh
# Coloque o diretório depot_tools no PATH conforme saída acima.
bash cobalt/build-android-arm64.sh --preflight
# Após instalar ferramentas e preparar Linux:
bash cobalt/build-android-arm64.sh
```

A verificação `--preflight` testa ferramentas, ambiente Linux e espaço disponível, mas **não** compila o motor. O workflow `Validate Flow Tube Cobalt experiment` verifica sintaxe do script; a compilação nativa real exige um runner muito mais robusto que nosso Gradle CI.

O script sincroniza um snapshot do Cobalt oficial, altera **somente** o pacote e rótulo experimental e tenta compilar o APK Cobalt Android ARM64, separado dos builds WebView da branch main. **Não executamos esse build nativo ainda; não há APK Cobalt validado.**

## Identidade visual integrada no script nativo

O processo agora baixa **as imagens oficiais do Flow Tube do próprio repositório `duboxe/Flow-Tube`** e as aplica aos recursos `ic_app.png`, `app_banner.png` e `cobalt_logo_1024.png` do código-fonte Cobalt **antes** da compilação GN/Ninja. São arquivos de imagem do Flow Tube, sem vínculo com a identidade do TizenTube. Usa os arquivos de imagem da raiz **do próprio checkout Flow Tube**; não depende de download do ramo `main` ou de arquivos do TizenTube.

**Atenção:** essas substituições ainda não foram compiladas; tamanho, proporções e aparência do splash precisam ser validados na TV Box. O texto `Dev. Du Boxe TV` no carregamento continua pendente de implementação nativa e o nome experimental do APK não é lançamento final.

## Não concluído / não afirmar que existe

1. Logo e banner são copiados pelo script para recursos Cobalt, mas **a compilação e o teste visual continuam pendentes**. A splash personalizada com texto **Dev. Du Boxe TV** ainda precisa de desenvolvimento nativo.
2. Revisão da assinatura, app ID, serviços JNI, configuração de codecs e DRM, licenças de terceiros e requisitos de plataforma.
3. Auditoria de atualização automática: a arquitetura Cobalt/Evergreen pode atualizar componentes; ainda não se demonstrou que os fluxos são inteiramente desativados.
4. Reproduzir YouTube, login, controle remoto, estabilidade e serviços de terceiros **não foi testado** nesse APK experimental.
5. SponsorBlock, DeArrow e filtragem de anúncios **não fazem parte do Cobalt básico**. São recursos independentes do projeto TizenTube e teriam de ser implementados e mantidos separadamente.
6. Não substitua `app-debug.apk` do Flow Tube pelo produto dessa compilação antes de validar em TV Box real.

## Arquitetura do projeto

- `app/` — cliente Flow Tube próprio (Gradle Android) já testado, baseado em WebView e código Java.
- `cobalt/` — receita **experimental** para build da engine nativa em checkout separado. O executável Cobalt não é uma biblioteca AAR que se possa adicionar ao `app/build.gradle`.
- `cobalt-experimental-output/` — destino dos APKs gerados pelo build externo, caso ele conclua.

**Atenção:** o script modifica identificador e nome experimentais e aplica imagens próprias do Flow Tube. Ele ainda **não produz a tela personalizada `Dev. Du Boxe TV`** pronta. Não aceitaremos um APK com marca incompleta como lançamento.

A implementação Cobalt final exigirá integrar identidade visual e inicialização do app na aplicação nativa GN/JNI, compilar e validar em dispositivos. A licença aberta permite modificações dentro das condições de cada componente, mas **não garante** que funcionalidades ou acessos ao YouTube continuarão disponíveis.

## Requisito que bloqueia a geração automática agora

O GitHub Actions de Cobalt (`.github/workflows/flow-tube-cobalt-native.yml`) exige um runner Linux **self-hosted** marcado `cobalt-builder`, com as ferramentas nativas e espaço suficiente para Chromium. O workflow leve de Gradle **não constrói Cobalt**. Nenhum artefato Cobalt foi gerado por este repositório até que um runner desse tipo esteja disponível e execute o pipeline nativo. Para manter o protótipo protegido, não mescle APKs WebView com o Cobalt experimental.
