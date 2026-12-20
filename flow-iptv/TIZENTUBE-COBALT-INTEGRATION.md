# Flow IPTV Pro + TizenTube Cobalt — plano de integração nativa

Status: planejamento técnico / prova de compatibilidade ARM32. Ainda não é APK integrado.

Branch de trabalho: `integration/flowpro-tizentube-native`.

## Decisão preservada
O objetivo é trazer a experiência Cobalt/TizenTube para o Flow IPTV Pro. A implementação pretendida é **nativa**, sem usar Android WebView como player e sem depender de iniciar o APK TizenTube externo. O app principal Flow IPTV Pro deve manter seu catálogo IPTV, login, ExoPlayer e navegação atuais.

O teste informado pelo usuário confirma que o APK oficial TizenTube Cobalt ARM32 abriu no dispositivo. Isso é somente uma validação de inicialização; ainda falta verificar busca, controle remoto, login, reprodução, áudio, suspensão e saída.

## Estado do Flow IPTV Pro neste branch
- Módulo Android: `flow-iptv/app`.
- Namespace: `br.com.duboxetv.flowiptv`.
- Application ID atual de teste: `br.com.duboxetv.flowiptv.testv7`.
- minSdk 24, targetSdk 28, compileSdk 35, Java 17.
- Player IPTV usa AndroidX Media3 / ExoPlayer.
- A Activity principal é Java nativa e não usa WebView.
- O manifesto declara launcher e Leanback launcher.
- O repositório também contém `app/` (outro aplicativo Flow Tube) e experimentos Cobalt; não confundir esses módulos com Flow IPTV Pro.

## O que a prova de abertura do TizenTube nos diz
A TV Box executa ao menos um binário ARM32 do TizenTube Cobalt. Isso torna ARM32 a primeira ABI-alvo para o protótipo. Não significa que o Cobalt já esteja integrado no APK Flow IPTV Pro nem que o motor possa ser adicionado como uma dependência Gradle.

## Arquitetura técnica necessária
Cobalt/Chromium é uma stack nativa grande construída com depot_tools, GN e Ninja, com bibliotecas e recursos próprios. O APK TizenTube contém o runtime Cobalt modificado e a implementação específica do fork. A integração no mesmo APK Flow IPTV Pro exige:
1. Fixar e auditar a tag/revisão pública do fork TizenTubeCobalt.
2. Mapear o shell Android, Activity, JNI, bibliotecas, recursos, serviços, intents, permissões e ciclo de vida.
3. Identificar todas as dependências/patches do fork TizenTube que diferem do Cobalt upstream.
4. Definir applicationId e assinatura únicos para Flow IPTV Pro; não reaproveitar o package ID do APK oficial.
5. Construir o alvo Android ARM32 em pipeline Linux nativo com SDK/NDK/depot_tools/GN/Ninja e espaço de disco/RAM adequados.
6. Criar uma Activity/área nativa no Flow IPTV Pro que inicialize e hospede corretamente o runtime Cobalt no mesmo processo/app, respeitando os requisitos do engine e sem WebView.
7. Preservar ExoPlayer e telas IPTV; navegação para a área YouTube deve poder voltar ao Flow sem perder sessão.
8. Empacotar licenças/NOTICE e validar atualização, assinatura, permissões e dependências de terceiros.
9. Testar controle remoto, login, busca, reprodução, áudio, pause/resume, saída e estabilidade em TV Box real.

## Por que não foi feita uma simples cópia do APK
Reempacotar o APK oficial, copiar apenas `libchrobalt.so` ou trocar o package ID não integra corretamente o motor: o Cobalt depende de código Java/JNI, recursos, serviços, assets, configurações e componentes do fork. Uma troca binária de pacote também pode quebrar caminhos e assinatura.


## Descoberta técnica adicional no fork v2.0.3

A revisão pública do fork mostra que a Activity Cobalt usa a classe `dev.cobalt.app.MainActivity`, o nome nativo de biblioteca `cobalt`, serviços para processos sandbox e uma configuração `cobalt.APP_URL` apontando para a experiência YouTube TV. Isso confirma que a UI não é um Android WebView convencional: o conteúdo é executado pelo runtime Cobalt/Chromium embarcado.

O alvo GN `//cobalt/android` gera componentes Java e JNI (por exemplo `cobalt_main_java`, bridges de áudio/vídeo e serviços). A integração precisa preservar esses componentes, além do target nativo que gera a biblioteca Cobalt. Não basta incluir somente `libcobalt.so` ou chamar uma URL com WebView.

O template de manifesto do shell de desenvolvimento marca `debuggable=true` e `profileable`; esse manifesto é explicitamente descrito como shell de desenvolvimento/CoAT. Para uma distribuição Flow Pro será necessário criar configuração de release própria, desativar flags de desenvolvimento e revisar permissões. Não reutilizar o APK de desenvolvimento como release.

## Primeira implementação segura escolhida

- Não inserir botão que abra o APK TizenTube externo como se fosse a integração solicitada.
- Não substituir a tela IPTV nem alterar o player Media3.
- Não incorporar binários pré-compilados do APK de terceiros sem origem, ABI, licença e compatibilidade de assinatura verificadas.
- Preparar o port nativo como módulo/target separado do Flow Pro e validar primeiro um shell Cobalt ARM32 com package id Flow próprio.
- Somente após esse shell funcionar será possível hospedar a Activity Cobalt na navegação do Flow Pro ou fundir o app shell com o módulo IPTV em um único APK. O ciclo de vida da Activity, processos sandbox e recursos devem ser preservados.

## Fases propostas
### Fase 1 — validar dispositivo
- [x] APK oficial ARM32 abriu no dispositivo (relato do usuário).
- [ ] Confirmar busca e navegação por controle remoto.
- [ ] Confirmar login e reprodução com imagem e som.
- [ ] Confirmar retorno ao launcher e estabilidade.

### Fase 2 — preparar fork nativo
- [ ] Fixar a revisão TizenTubeCobalt v2.0.3.
- [ ] Fazer inventário das alterações de TizenTube sobre Cobalt upstream.
- [ ] Auditar licenças e dependências.
- [ ] Preparar build reprodutível ARM32.
- [ ] Validar o APK Cobalt personalizado de forma independente antes de acoplar ao Flow Pro.

### Fase 3 — integrar ao Flow IPTV Pro
- [ ] Implementar módulo/Activity nativa de hospedagem Cobalt.
- [ ] Integrar navegação com o menu Flow IPTV Pro.
- [ ] Manter login IPTV separado do login Google/YouTube.
- [ ] Testar retorno ao IPTV e ciclo de vida.
- [ ] Gerar build ARM32 de teste e depois avaliar ARM64.

## Critérios para considerar concluído
Nenhuma etapa será marcada como concluída apenas por abrir o APK externo. A integração só estará pronta quando o runtime Cobalt estiver dentro do pacote Flow IPTV Pro, sem WebView e sem exigir a instalação do TizenTube separado, e todos os testes acima forem aprovados.
