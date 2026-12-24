# GymTracker

Aplicação Android para registar e acompanhar treinos de ginásio. Projeto individual desenvolvido no âmbito da unidade curricular de **Computação Móvel**, no 3.º ano da licenciatura em Informática, em **Kotlin**.

A versão marcada com a tag `cm-base` é a base estável do projeto.

## Funcionalidades

- **Autenticação:** registo e login por email, login com Google (Credential Manager), reposição da palavra-passe e fim de sessão.
- **Catálogo de exercícios:** pesquisa por nome, músculo ou equipamento, filtro por músculo e seleção de vários exercícios para criar um treino.
- **Favoritos:** separador próprio no catálogo, por utilizador.
- **Treinos:** criar, editar, duplicar e apagar. Um treino passa por três estados: rascunho, em curso e concluído.
- **Volume:** peso total levantado, calculado a partir das séries (peso x repetições).
- **Offline-first:** a app funciona sem rede e sincroniza com o Firestore quando ela volta.

## Tecnologias

| Área | Tecnologia |
|---|---|
| Interface | Jetpack Compose, Material 3, Navigation |
| Arquitetura | MVVM + Repository, Coroutines, StateFlow |
| Dados locais | Room (versão 4 do schema) com KSP |
| Dados remotos | Firebase Authentication, Cloud Firestore |
| API de exercícios | Retrofit + Gson, dados de [free-exercise-db](https://github.com/yuhonas/free-exercise-db) |

## Arquitetura

O Room é a fonte de verdade da interface. Os ecrãs observam o Room, e a sincronização com o Firestore corre em segundo plano.

```
Ecrãs (Compose) -> ViewModel -> Repository -> Room (local)
                                           -> Firestore (remoto, em segundo plano)
                                           -> API de exercícios (Retrofit)
```

Código em `app/src/main/java/com/example/gymtrackermobile/`:

- `data/local`: base de dados Room, DAOs e migrações
- `data/remote`: API de exercícios, Firestore e login Google
- `data/repository`: regras de acesso aos dados
- `model`: entidades e cálculos
- `ui`: navegação, ecrãs, componentes e tema
- `viewmodel`: estado de cada ecrã

### Sincronização

- Cada treino alterado fica com `needsSync = 1` até o Firestore confirmar a escrita.
- Os treinos usam UUID, por isso reenviar o mesmo treino não o duplica.
- Em caso de conflito, ganha a versão com o `updatedAt` mais recente.
- Apagar é lógico: o treino recebe a data em `deletedAt` e deixa de aparecer. O documento continua no Firestore, para os outros dispositivos saberem que foi apagado.

## Como compilar

Requisitos: Android Studio (ou o Android SDK), ligação à internet na primeira compilação e um dispositivo ou emulador com Android 10 (API 29) ou superior. O login com Google precisa dos serviços do Google Play.

O ficheiro `app/google-services.json` **não está no repositório**. Sem ele, o projeto não compila. Há duas formas de o obter:

- pedi-lo ao autor do projeto; ou
- criar um projeto no [Firebase](https://console.firebase.google.com/):
  1. Adicionar uma app Android com o pacote `com.example.gymtrackermobile` e a impressão SHA-1 da chave de debug.
  2. Ativar o login por email/palavra-passe e por Google.
  3. Criar a base de dados Firestore e publicar as regras de `firestore.rules`.
  4. Descarregar o `google-services.json` para a pasta `app/`.

Depois, na raiz do projeto (Windows):

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
```

## Testes

```powershell
# Testes unitários: volume e estados do treino
.\gradlew.bat testDebugUnitTest

# Testes no emulador ou dispositivo: DAO de treinos e migração do Room da versão 3 para a 4
.\gradlew.bat connectedDebugAndroidTest
```

## Segurança

- As regras em `firestore.rules` só deixam cada utilizador ler e escrever os seus próprios dados.
- `google-services.json`, `local.properties` e chaves de assinatura ficam fora do repositório.

## Limitações conhecidas

- Os nomes e as instruções dos exercícios estão em inglês, tal como vêm da API.
- Retirar um favorito num dispositivo ainda não o retira dos outros.
- Se a API falhar no primeiro arranque, a app mostra uma lista reduzida de 7 exercícios.
