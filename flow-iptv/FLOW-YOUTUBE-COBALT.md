# Flow IPTV Pro — Flow YouTube (Cobalt nativo)

## Decisões confirmadas
- Nome do aplicativo: **Flow IPTV Pro**.
- Nome da nova área: **Flow YouTube**.
- Primeira ABI de teste: Android ARM32 (o usuário confirmou que o APK oficial TizenTube Cobalt ARM32 abre no dispositivo).
- Objetivo final: um único APK Flow IPTV Pro com o runtime Cobalt nativo integrado, sem Android WebView e sem exigir instalação separada do TizenTube.
- O módulo IPTV atual, incluindo Media3/ExoPlayer, login, canais, filmes e séries, deve permanecer funcional.

## Arquitetura-alvo
```
Flow IPTV Pro (applicationId atual)
├── IPTV
│   └── Media3 / ExoPlayer (inalterado)
└── Flow YouTube
    ├── Activity / navegação Android nativa
    ├── integração JNI do Cobalt
    ├── runtime Cobalt/Chromium (bibliotecas nativas)
    ├── serviços/processos auxiliares requeridos pelo Cobalt
    └── recursos, assets e configuração do fork TizenTube
```

## Regras de integração
1. O Flow YouTube será uma área interna do Flow IPTV Pro, não um botão que inicia outro pacote.
2. Não usar WebView como substituto do runtime Cobalt.
3. Não copiar apenas uma .so nem reempacotar o APK oficial: Activity, JNI, recursos, assets, serviços e sandbox precisam corresponder à mesma revisão do fork.
4. Fixar a origem e revisão do fork público TizenTube Cobalt; preservar LICENSE, NOTICE e avisos de terceiros.
5. Manter applicationId e assinatura do Flow IPTV Pro; não reutilizar o package ID oficial do TizenTube.
6. Isolar a integração em módulo/feature para não alterar o player IPTV enquanto o Cobalt é validado.
7. Só ativar o item Flow YouTube no menu de produção depois de a integração nativa estar compilada e passar os testes.

## Etapas de implementação
### A. Diagnóstico e build reprodutível do Cobalt
- [ ] Fixar tag/commit do fork e conferir submodules/deps.
- [ ] Registrar versões de depot_tools, Python, Java, Android SDK/NDK, GN e Ninja.
- [ ] Diagnosticar o erro V8: `./clang_x86_v8_arm/bytecode_builtins_list_generator` ausente durante `generate_bytecode_builtins_list`.
- [ ] Conferir se o target host-tool `bytecode_builtins_list_generator` está declarado e construído para host Linux, antes do target Android ARM.
- [ ] Corrigir a causa no GN/toolchain ou dependências, sem apagar o output existente até confirmar se ele pode ser reutilizado.
- [ ] Gerar um APK shell Cobalt Flow experimental ARM32 e validar em dispositivo.

### B. Portar o runtime para o pacote Flow IPTV Pro
- [ ] Inventariar Activity, Application, JNI, bibliotecas, serviços sandbox, permissões, providers, assets e recursos do fork.
- [ ] Definir estratégia de mesma aplicação/processo e ciclo de vida; não presumir que copiar a Activity seja suficiente.
- [ ] Integrar targets GN/NDK e empacotamento ABI ao build Android do Flow IPTV Pro.
- [ ] Implementar entrada/saída entre IPTV e Flow YouTube preservando estado e foco do controle remoto.
- [ ] Garantir que login Google/YouTube permaneça independente das credenciais IPTV.

### C. Qualidade e release
- [ ] Navegação por D-pad/controle remoto e teclado de busca.
- [ ] Login, busca, reprodução, áudio, pausa, fullscreen e retorno.
- [ ] Testar fechar/reabrir, suspensão e reinicialização da TV Box.
- [ ] Confirmar que canais, filmes, séries e Media3 continuam funcionando.
- [ ] Build release sem flags de debug, assinatura própria e inventário de licenças.
- [ ] Validar ARM32; depois preparar ARM64.


## APK de teste enviado pelo usuário — análise de ABI

O arquivo `Flow_Tube_Teste(1).apk` enviado em 20/12/2026 foi inspecionado como ZIP/APK. Ele contém bibliotecas nativas somente em:
- `lib/arm64-v8a/libchrobalt.so`
- `lib/arm64-v8a/libchrome_crashpad_handler.so`

Não há diretório `lib/armeabi-v7a/` no APK. Portanto, este arquivo é **ARM64-only**, não ARM32. Em uma TV Box/emulador 32-bit, ele não é um pacote compatível e pode falhar ao iniciar ou fechar quando o runtime nativo é carregado.

### Requisito confirmado
- [x] O usuário confirmou que o dispositivo precisa de ARM32.
- [ ] Gerar e validar um APK que inclua `lib/armeabi-v7a/` com todas as bibliotecas Cobalt/Crashpad necessárias.
- [ ] Confirmar ABI do sistema/dispositivo via `adb shell getprop ro.product.cpu.abilist` e `adb shell getprop ro.zygote`.
- [ ] Testar instalação limpa, inicialização, busca e reprodução no dispositivo 32-bit.

**Não gerar apenas APK arm64 nem considerar universal.** ARM32 (armeabi-v7a) é requisito obrigatório para o primeiro release Flow YouTube. A compilação anterior usou o target `android-arm`; o build final deve verificar a presença das bibliotecas armeabi-v7a no APK antes de disponibilizar.

## Erro atual da compilação
O log enviado mostra falha em:
```
FileNotFoundError: [Errno 2] No such file or directory:
./clang_x86_v8_arm/bytecode_builtins_list_generator
```
A chamada é feita por `v8/tools/run.py` ao gerar `gen/v8/builtins-generated/bytecodes-builtins-list.h`. O log, isoladamente, não prova se o executável host não foi construído, se o caminho relativo do action está incorreto ou se a configuração GN escolheu um toolchain errado. Não mascarar o erro copiando/renomeando binários: primeiro inspecionar o target gerador e o comando Ninja completo em `out/android-arm_qa/siso_output`/ `siso_failed_commands.sh`.

## Critério de conclusão
A integração só será considerada concluída quando o mesmo APK Flow IPTV Pro contiver o runtime Cobalt nativo e executar o YouTube sem WebView e sem instalar outro app, com os testes de regressão IPTV aprovados.
