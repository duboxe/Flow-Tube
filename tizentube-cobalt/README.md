# Flow Tube + TizenTube Cobalt — auditoria e plano de integração

Status: **AUDITORIA / PROVA DE CONCEITO — não é versão de produção**  
Branch: `integration/tizentube-cobalt-audit`  
Projeto principal preservado: `app/` e o APK Flow Tube atual não são substituídos nesta etapa.

## 1. Decisão de arquitetura

A primeira entrega será um **aplicativo companheiro independente**, com pacote Android próprio e identidade Flow Tube, baseado no projeto público TizenTube Cobalt. O app Flow Tube atual continuará sendo um produto separado.

Não vamos tentar colocar o motor Cobalt dentro do Gradle do Flow Tube como se fosse uma dependência AAR. Cobalt/Chromium é uma árvore nativa GN/Ninja, com bibliotecas, processos sandbox, JNI, serviços e recursos próprios. A separação reduz risco de regressão e permite validar o player sem alterar o app atual.

Uma futura entrada/atalho dentro do Flow Tube pode apenas iniciar o aplicativo companheiro por Intent quando ele estiver instalado. Isso não significa que a interface Cobalt estará embutida na Activity do Flow Tube.

## 2. Fontes verificadas

- Projeto: https://github.com/reisxd/TizenTubeCobalt
- Release auditada: [v2.0.3](https://github.com/reisxd/TizenTubeCobalt/releases/tag/v2.0.3)
- APK ARM32 publicado: `cobalt-arm.apk` (80,570,825 bytes, aproximadamente 76.8 MiB).
- APK ARM64 publicado: `cobalt-arm64.apk` (153,048,724 bytes, aproximadamente 146 MiB).
- README do projeto descreve Cobalt como runtime para apps HTML5 e lista bloqueio de anúncios, SponsorBlock, controle de velocidade e DeArrow.
- O `cobalt/android/BUILD.gn` da tag v2.0.3 define o package id `io.gh.reisxd.tizentube.cobalt`.
- O manifesto-template da mesma tag inicia `dev.cobalt.app.MainActivity` e aponta o app para YouTube TV com `additionalDataUrl=http://localhost:8012/apps/YouTube`. Portanto, o comportamento TizenTube depende também da implementação e dos recursos incluídos no fork; não basta compilar o Cobalt upstream limpo.

## 3. Auditoria do Flow Tube atual

- Aplicativo Android Java/Gradle em `app/`.
- Application ID atual: `br.com.duboxetv.flowtube`.
- `minSdk 24`, `targetSdk 28`, `compileSdk 35`.
- Build documentado com JDK 17 e Gradle 8.9.
- Activity atual usa Android WebView para `https://www.youtube.com/tv`; o README reconhece que isso não equivale ao cliente Cobalt.
- Os workflows `.github/workflows/android-build.yml` e `.github/workflows/flow-tube-cobalt-native.yml` são separados.


## 3.1 Auditoria do APK 2.0.2 enviado nesta conversa

O arquivo recebido `tizentube2.0.2(2).apk` foi inspecionado localmente (manifesto Android e conteúdo ZIP):

- `versionName=2.0.2`, `versionCode=202`.
- Package id: `io.gh.reisxd.tizentube.cobalt`.
- `minSdkVersion=24`, `targetSdkVersion=36`, compilado com SDK 36.
- Contém somente bibliotecas nativas `armeabi-v7a` (`libchrobalt.so` e Crashpad); é um APK ARM32, não universal.
- Manifesto marca `android:debuggable=true`. Antes de qualquer redistribuição, isso precisa ser esclarecido/corrigido no processo oficial de release, não apenas reempacotado às cegas.
- Exige OpenGL ES 2.0 e declara Leanback opcional.

Consequência: este APK 2.0.2 pode ser usado apenas como teste inicial em aparelho que aceite apps ARM32. Uma TV Box ARM64-only não será compatível com esse binário. Para a avaliação, preferir também o release oficial 2.0.3 ARM64 quando o dispositivo suportar 64 bits. O APK 2.0.2 enviado não deve ser considerado o candidato final de distribuição.


## 3.2 Teste manual informado — TV Box ARM32

Em 20/12/2026, o usuário confirmou que a versão ARM32 **abriu** no dispositivo de teste.

- [x] Inicialização / abertura do aplicativo ARM32 confirmada pelo usuário.
- [ ] Navegação completa com controle remoto.
- [ ] Busca e teclado virtual.
- [ ] Login e reprodução de vídeo.
- [ ] Áudio, fullscreen e retorno após suspensão.
- [ ] Estabilidade após fechar e abrir novamente.

Este resultado confirma somente a inicialização no dispositivo ARM32 testado; não comprova ainda todos os recursos nem compatibilidade universal com TV Boxes.

## 4. Diferença crítica encontrada no experimento Cobalt existente

O script `cobalt/build-android-arm64.sh` atual faz checkout de `https://github.com/youtube/cobalt.git` em uma revisão fixada. Isso compila Cobalt upstream, não o fork `reisxd/TizenTubeCobalt` v2.0.3. Logo, esse script não deve ser tratado como pipeline capaz de produzir os recursos TizenTube (adblock, SponsorBlock, DeArrow, app local e integrações).

O workflow nativo existente exige runner self-hosted com label `cobalt-builder`, além de depot_tools, SDK Android, GN/Ninja e muito espaço em disco/RAM. Não há prova de que esse runner esteja provisionado; não há APK Cobalt personalizado validado por esse workflow.

## 5. Estratégia recomendada em fases

### Fase 1 — validação do APK oficial sem rebranding

1. Instalar o release oficial v2.0.3 em uma TV Box de teste, sem substituir o Flow Tube.
2. Confirmar ABI do aparelho (ARM32 ou ARM64), versão Android, OpenGL ES, espaço e memória.
3. Testar inicialização, controle remoto, teclado virtual, busca, login Google, reprodução, áudio, fullscreen, suspensão/retorno, saída e estabilidade.
4. Confirmar quais funções do README realmente funcionam no dispositivo.
5. Guardar logs de falha e não distribuir ainda.

Motivo: validar primeiro o binário oficial evita gastar recursos compilando uma árvore Chromium/Cobalt enorme antes de provar compatibilidade de hardware.

### Fase 2 — aplicativo companheiro com marca Flow

1. Fazer fork rastreável da tag v2.0.3 em repositório/branch separado.
2. Auditar e preservar os avisos de licença de Chromium, Cobalt e todas as dependências de terceiros.
3. Definir novo package id (não reutilizar `io.gh.reisxd.tizentube.cobalt` para evitar colisão com a versão oficial instalada).
4. Alterar nome, ícone, banner, splash e créditos para Flow Tube / Dev. Du Boxe TV.
5. Revisar permissões, serviços, assinatura, atualizações e endpoints antes do build.
6. Compilar ARM32 e ARM64 em runner Linux dedicado, com espaço, RAM e toolchains compatíveis.
7. Validar APK, assinatura, ABI e manifesto automaticamente; publicar somente como experimental.

### Fase 3 — atalho opcional no Flow Tube principal

- Adicionar uma opção "YouTube" que verifica a instalação pelo package id Flow companheiro e inicia sua Activity.
- Se não estiver instalado, mostrar instrução de instalação em vez de fechar o Flow.
- Não compartilhar senha XC nem coletar credenciais Google no Flow.
- Não alegar incorporação na mesma Activity: Android fará a troca para o app companheiro.
- Preservar o comportamento atual do Flow se o companheiro estiver ausente ou falhar.

## 6. Licenças e distribuição

A página do repositório TizenTubeCobalt indica licença BSD-3-Clause para a base, mas o checkout contém componentes Chromium/Cobalt e dependências com avisos próprios. A licença do repositório TizenTube (projeto Tizen separado) não deve ser automaticamente atribuída a todo o código TizenTubeCobalt; cada arquivo e dependência precisa ser verificado. Antes de distribuir um fork ou APK reempacotado, incluir os textos de licença/NOTICE exigidos, manter atribuições e verificar obrigações de componentes incorporados.

Não remover marcas ou avisos obrigatórios dos autores. A marca Flow deve identificar apenas a personalização do distribuidor, sem sugerir endosso oficial de Google, YouTube ou ReisXD.

## 7. Critérios de aceite antes de chamar de final

- [ ] APK oficial 2.0.3 instala e abre em pelo menos uma TV Box ARM32 e uma ARM64.
- [ ] Controle remoto funciona em todas as telas principais.
- [ ] Login e reprodução foram testados sem armazenar credenciais do usuário no Flow.
- [ ] Sem crash ao abrir, voltar, sair ou retomar.
- [ ] APK personalizado usa package id próprio e assinatura própria.
- [ ] Ícone, banner, splash e nome Flow foram verificados na launcher e dentro do app.
- [ ] Licenças e avisos de terceiros foram incluídos.
- [ ] Política de atualização foi compreendida e testada.
- [ ] Build limpo reproduzível e artefatos ARM32/ARM64 validados.
- [ ] APK companheiro testado sem alterar ou substituir o Flow Tube principal.

## 8. Limites desta etapa

Esta branch documenta a auditoria e o plano. Não copia centenas de MB/GB de Chromium para o repositório Flow, não reempacota o APK oficial, não altera o app principal e não afirma que uma integração ou compilação nativa já foi concluída.
