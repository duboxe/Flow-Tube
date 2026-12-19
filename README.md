# Flow Tube — Android TV independente

Aplicativo próprio da **Dev. Du Boxe TV**, desenvolvido neste repositório com Java e Android WebView. Não é um fork do TizenTube, não embute seu código, sua engine Cobalt ou seu atualizador.

## Versão 0.3.0-dev

- Logo e banner Flow Tube personalizados e tela inicial **Dev. Du Boxe TV**.
- Acesso ao YouTube TV via WebView do Android, com JavaScript e armazenamento web.
- Navegação normal do YouTube pelo controle remoto, conforme compatibilidade do WebView da TV Box.
- **Menu nativo** pelas teclas **Menu** ou **Info**: Início do YouTube, Recarregar página, Sobre e Sair.
- Tratamento de falha de carregamento com botão **Tentar novamente**.
- Sem checagem automática de versões ou instalação de outros APKs.
- Application ID: `br.com.duboxetv.flowtube`.

## Compilar e instalar

O workflow `.github/workflows/android-build.yml` compila um APK de depuração no GitHub Actions para `main` e pull requests. Abra a execução concluída e baixe **Artifacts → Flow-Tube-debug-APK**. Extraia `app-debug.apk` e instale numa Android TV de teste.

Alternativamente, use Android Studio, Android SDK 35, JDK 17 e Gradle 8.9 com `gradle assembleDebug`.

## Limitações importantes

Este aplicativo é **independente do TizenTube**, mas ainda **não equivale a um cliente YouTube completo**. Ele depende do serviço web do YouTube e do WebView instalado. Login, reprodução, codecs, recursos de busca, histórico e inscrições dependem do serviço e da plataforma. Não implementa Cobalt, SponsorBlock, DeArrow, bloqueador de anúncios, download de vídeos ou API própria do YouTube.

A compilação de um APK não comprova a reprodução em todos os aparelhos. Valide numa TV Box real antes de distribuir. A versão debug não deve ser tratada como release assinada para publicação.

## Próximas etapas

Ampliar funções próprias, testar em diferentes dispositivos Android TV e escolher integrações compatíveis com as APIs e condições de uso aplicáveis, sem prometer as mesmas funções ou tamanho de outros aplicativos.
