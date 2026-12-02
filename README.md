# obsidian-headless-android

App Android que mantém uma vault do [Obsidian Sync](https://obsidian.md/sync) sincronizada **em segundo plano**, sem Termux e sem abrir o Obsidian, usando o cliente oficial [`obsidian-headless`](https://github.com/obsidianmd/obsidian-headless).

*Android app that keeps an Obsidian Sync vault synced in the background — no Termux, no need to open Obsidian — by running the official `obsidian-headless` client.*

> **Projeto não oficial**, sem vínculo nem endosso da Obsidian. Exige assinatura ativa do Obsidian Sync. O `obsidian-headless` está em beta aberto e tem issues abertas de exclusão indevida de arquivos remotos ([#19](https://github.com/obsidianmd/obsidian-headless/issues/19), [#28](https://github.com/obsidianmd/obsidian-headless/issues/28)): faça backup antes de usar. O app tem uma trava para esse caso: se o motor anunciar a exclusão no servidor de um arquivo que ainda existe no aparelho, o app o derruba antes do envio, pausa o sync e avisa. Exclusões feitas por você, inclusive de pastas inteiras, não são afetadas.

## Download

APK assinado na [página de releases](https://github.com/gcp007-ops/obsidian-headless-android/releases/latest). Android 11 ou superior, arm64. Interface em inglês e português (escolha em Configurações → Idioma, ou nas configurações de idioma por app do Android 13+).

*Signed APK on the [releases page](https://github.com/gcp007-ops/obsidian-headless-android/releases/latest). Android 11+, arm64. The app is available in English and Portuguese (Settings → Language, or Android 13+ per-app language settings).*

## Estado

MVP funcionando, em uso diário num Galaxy Tab S9 Ultra (Android 16).

## O que o app faz

1. **Detecção:** encontra o app Obsidian (`md.obsidian`) e as vaults no armazenamento do aparelho (pastas com `.obsidian/`); recusa vault guardada no armazenamento privado do app.
2. **Runtime embutido:** traz Node.js ≥ 22 e o módulo nativo `better-sqlite3` compilados para Android arm64. O `obsidian-headless` **não é redistribuído** (licença proprietária): é baixado do npm no próprio aparelho, em versão fixada e com integridade conferida.
3. **Assistente:** login (e-mail, senha, 2FA), escolha do cofre remoto, `sync-setup` com nome de dispositivo próprio, exclusões e estratégia de conflito definidas **antes** do primeiro sync, carga inicial `pull-only` numa pasta vazia e só depois `bidirectional`.
4. **Serviço:** serviço em primeiro plano com `ob sync --continuous`, religamento automático, reinício preventivo periódico e retomada após reiniciar o aparelho; modo agendado para aparelhos que vivem na bateria.
5. **Estado visível:** notificação fixa, bloco nas configurações rápidas e widget com sincronizado / sincronizando / erro / parado há N min.
6. **Reversão:** um toque desfaz o vínculo (`sync-unlink`) para voltar ao Sync nativo do app.

O que continua com o usuário: instalar o APK, conceder "acesso a todos os arquivos", isentar o app da otimização de bateria, fazer login e informar a senha de criptografia de ponta a ponta, quando houver.

## O que já foi testado num aparelho real

- carga inicial de ~13.700 arquivos em modo só baixar, depois envio nos dois sentidos;
- mudança feita no computador chega ao tablet em segundos, e vice-versa, inclusive exclusões;
- motor derrubado à força volta sozinho; depois de reiniciar o aparelho, o sync volta sozinho no primeiro desbloqueio;
- seletor de pasta do sistema, criação de pasta, pastas excluídas, tipos de arquivo e categorias de `.obsidian`.

A lista de plugins core ativos (`core-plugins.json`) nunca é sincronizada: ela carrega o liga/desliga do próprio Sync do Obsidian, que precisa ficar desligado neste aparelho e ligado nos outros.

## Compilar e instalar

Requisitos: JDK 21, Android SDK (API 35), `curl`, `shasum` e `tar`.

```sh
scripts/fetch-runtime.sh        # baixa os pacotes Termux fixados em runtime.lock, confere SHA-256 e monta jniLibs
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release assinada: defina `OBSYNC_KEYSTORE` (caminho do keystore) e `OBSYNC_KEYSTORE_PASSWORD` e rode `./gradlew assembleRelease`. Sem essas variáveis o APK de release sai sem assinatura.

O runtime (Node.js e bibliotecas) vem dos pacotes do Termux, cada um sob a própria licença; os binários não ficam no git. No primeiro uso o app baixa o `obsidian-headless` do npm e confere a integridade.

Em aparelhos Samsung, coloque o app em Configurações → Bateria → Limites de uso em segundo plano → Apps que nunca entram em suspensão (o app mostra um atalho).

## Regra de convivência

Um método de sync por dispositivo: com este app ativo, o plugin principal **Sync** do Obsidian fica desligado no aparelho.

## Projetos relacionados

- [obsidianmd/obsidian-headless](https://github.com/obsidianmd/obsidian-headless): cliente oficial usado como motor.
- [Tópico do fórum #118565](https://forum.obsidian.md/t/obsidian-sync-fix-android-vault-now-syncs-without-ever-opening-obsidian/118565): o mesmo motor rodando no Termux.
- [alexjbarnes/vault-sync](https://github.com/alexjbarnes/vault-sync): cliente não oficial em Go do protocolo do Obsidian Sync.
- [DovieW/obsidian-android-sync](https://github.com/DovieW/obsidian-android-sync): sync por Git + Termux + Tasker.

## Licença

MIT. A licença cobre só o código deste repositório; o `obsidian-headless` segue a licença da Obsidian.
