# Validação ARM32 e próxima fase

## Resultado confirmado
O usuário informou que o APK oficial TizenTube Cobalt ARM32 abriu na TV Box/emulador de teste. Isso confirma a inicialização básica no dispositivo testado, mas não comprova login, reprodução, navegação completa ou estabilidade.

## Próximos testes no dispositivo
- [x] Instalação e abertura do APK ARM32.
- [ ] Navegar por Home, busca, configurações e biblioteca com o controle remoto.
- [ ] Fazer login Google, se o usuário optar por isso, diretamente no TizenTube.
- [ ] Reproduzir vídeo com imagem e som.
- [ ] Testar pausa, avanço, retorno e fullscreen.
- [ ] Sair e abrir novamente sem travar a launcher.
- [ ] Testar reinicialização do dispositivo.

## Plano de produto
1. Manter o Flow Tube atual intacto.
2. Manter TizenTube Cobalt como app independente durante a validação.
3. Criar uma versão companheira personalizada somente a partir de um fork rastreável do código público v2.0.3, preservando LICENSE, NOTICE e avisos de dependências.
4. Usar um applicationId próprio para evitar colisão com o TizenTube oficial instalado.
5. Personalizar nome, ícone, banner e splash apenas após confirmar os pontos de extensão permitidos no código.
6. Compilar primeiro ARM32, depois ARM64 em pipeline próprio; validar assinatura e instalação limpa/upgrade.
7. Só depois adicionar ao Flow Tube principal um atalho opcional para abrir o companheiro instalado.

## Limite
Esta etapa não reempacota o APK oficial, não troca package id por edição binária e não afirma que a interface Cobalt está incorporada ao Flow Tube. A compilação Chromium/Cobalt exige pipeline nativo específico e não é uma dependência Gradle comum.
