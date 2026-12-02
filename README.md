# obsidian-headless-android

App Android que mantém uma vault do [Obsidian Sync](https://obsidian.md/sync) sincronizada **em segundo plano**, sem Termux e sem abrir o Obsidian, usando o cliente oficial [`obsidian-headless`](https://github.com/obsidianmd/obsidian-headless).

*Android app that keeps an Obsidian Sync vault synced in the background — no Termux, no need to open Obsidian — by running the official `obsidian-headless` client.*

> **Projeto não oficial**, sem vínculo nem endosso da Obsidian. Exige assinatura ativa do Obsidian Sync. O `obsidian-headless` está em beta aberto e tem issues abertas de exclusão de arquivos remotos: faça backup antes de usar.

## Estado

Em desenho. Nada utilizável ainda.

## O que o app faz (desenho)

1. **Detecção:** encontra o app Obsidian (`md.obsidian`) e as vaults no armazenamento do aparelho (pastas com `.obsidian/`); recusa vault guardada no armazenamento privado do app.
2. **Runtime embutido:** traz Node.js ≥ 22 e o módulo nativo `better-sqlite3` compilados para Android arm64. O `obsidian-headless` **não é redistribuído** (licença proprietária): é baixado do npm no próprio aparelho, em versão fixada e com integridade conferida.
3. **Assistente:** login (e-mail, senha, 2FA), escolha do cofre remoto, `sync-setup` com nome de dispositivo próprio, exclusões e estratégia de conflito definidas **antes** do primeiro sync, carga inicial `pull-only` numa pasta vazia e só depois `bidirectional`.
4. **Serviço:** serviço em primeiro plano com `ob sync --continuous`, religamento automático, reinício preventivo periódico e retomada após reiniciar o aparelho; modo agendado para aparelhos que vivem na bateria.
5. **Estado visível:** notificação fixa, bloco nas configurações rápidas e widget com sincronizado / sincronizando / erro / parado há N min.
6. **Reversão:** um toque desfaz o vínculo (`sync-unlink`) para voltar ao Sync nativo do app.

O que continua com o usuário: instalar o APK, conceder "acesso a todos os arquivos", isentar o app da otimização de bateria, fazer login e informar a senha de criptografia de ponta a ponta, quando houver.

## Regra de convivência

Um método de sync por dispositivo: com este app ativo, o plugin principal **Sync** do Obsidian fica desligado no aparelho.

## Projetos relacionados

- [obsidianmd/obsidian-headless](https://github.com/obsidianmd/obsidian-headless): cliente oficial usado como motor.
- [Tópico do fórum #118565](https://forum.obsidian.md/t/obsidian-sync-fix-android-vault-now-syncs-without-ever-opening-obsidian/118565): o mesmo motor rodando no Termux.
- [alexjbarnes/vault-sync](https://github.com/alexjbarnes/vault-sync): cliente não oficial em Go do protocolo do Obsidian Sync.
- [DovieW/obsidian-android-sync](https://github.com/DovieW/obsidian-android-sync): sync por Git + Termux + Tasker.

## Licença

MIT. A licença cobre só o código deste repositório; o `obsidian-headless` segue a licença da Obsidian.
