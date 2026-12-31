# Gerenciador de Contas

App Android para cuidar das suas contas secundárias do Roblox no **Blox Fruits**: guarda nome, senha e frutas de cada uma, avisa quando já dá para rodar outra fruta e ajuda a decidir as trocas.

![Telas do app: contador de tempo com as duas lojas, janelinha por cima do jogo, aba da loja, última vez de cada fruta, calendário de uma fruta na loja, valores de troca, troca com um gamepass e widget da loja](docs/telas.webp)

## O que ele faz

- **Contas**: nome, senha, anotações e uma cor para cada conta. Dá para copiar o nome e a senha com um toque e ver quanto valem as frutas de cada uma. A **busca** acha uma conta pelo nome ou mostra em quais contas uma fruta está guardada.
- **Contador de tempo**: rodou a fruta no jogo? Toque em **Feito**. A conta fica bloqueada por 2 horas e o celular avisa quando ela libera, mesmo com o app fechado ou depois de reiniciar o aparelho.
- **Ir fazer**: toque antes de abrir o jogo e o app deixa uma notificação na barra. Depois de girar, puxe a barra e toque em **Marcar feito**: as 2 horas começam ali, e uma janelinha pergunta por cima do jogo qual fruta saiu.
- **Resumo dos giros**: diga qual fruta saiu e se você guardou ou jogou fora. O app mostra os giros de cada dia e quantas vezes cada fruta já saiu para você.
- **Loja**: uma aba só para as duas lojas de frutas. Mostra o que está à venda agora na loja normal e na da Ilha da Miragem, com o preço, quanto vale na troca e quanto falta para mudar. A normal muda a cada 4 horas (1h, 5h, 9h, 13h, 17h e 21h no horário de Brasília) e a Miragem, a cada 2. Também diz **quão rara é aquela loja**, onde comprar, como achar a Miragem, o que o seu beli compra e quanto rende cada Robux, e compartilha tudo em uma imagem.
- **Histórico das lojas**: o app anota cada troca das duas lojas, até fechado. Busque uma fruta para ver **quando ela veio pela última vez**, todas as datas em um calendário, a maior espera e a chance de vir nas próximas 24 horas. A loja normal já vem com o ano de 2026 inteiro.
- **Avisos da loja**: toque no sino e escolha os horários. O aviso pode vir em toda troca, só com frutas lendárias ou míticas, ou só com as da sua **lista de desejos**. Tem também a **última chamada**, 15 minutos antes de uma desejada sair, e a **loja fixa nas notificações**, para ver o que está à venda sem sair do jogo.
- **Ficha da fruta**: as 47 frutas do jogo já vêm cadastradas, com imagem, raridade, valor de troca, procura, preço no jogo e em Robux, quando veio na loja pela última vez, chance de vir de novo e ataques.
- **Valores de troca**: a tabela da comunidade **se atualiza sozinha** quando há internet. Ela mostra quanto valem as frutas, normais e permanentes, e os gamepasses, se a procura é alta e se estão pagando a mais ou a menos. Quer usar outro valor? Digite, e ele fica no lugar do da tabela até você apagar.
- **Calculadora de trocas**: monte os dois lados com frutas, **gamepasses** e pergaminhos e veja quem sai ganhando, em valor e em porcentagem. Ela avisa quando a diferença de preço passa do que o jogo costuma aceitar e **sugere quais frutas suas oferecer** pelo que você quer. Cada gamepass tem uma ficha com o que ele faz, o preço em Robux e a regra do jogo para trocar.
- **Widgets**: dois quadros para a tela inicial do celular. Um mostra quais contas já estão liberadas e quanto falta para as outras; o outro, o que as duas lojas têm agora.
- **Presentes de Natal**: até o evento acabar, em 4 de janeiro de 2027, um contador mostra quando cai o próximo presente no Polo Norte e avisa 10 minutos antes.
- **Cópia de segurança**: salva as contas, as frutas, os seus valores e a lista de desejos em um arquivo protegido por senha, para trocar de celular. O histórico das lojas fica de fora.

Suas contas ficam só no seu celular, com as senhas criptografadas por uma chave que não sai do aparelho. O app só usa a internet para ler duas páginas do site do Vulcan: o [estoque da loja](https://vulcanvalues.com/stock) e a [tabela de valores](https://vulcanvalues.com/values). Sem internet, a loja mostra só o contador e o histórico, os valores ficam os da última vez e todo o resto funciona igual.

### De onde vêm os números

- **Valor de troca**: vem da [tabela do Vulcan](https://vulcanvalues.com/values), um bot de Discord feito por fãs. O jogo não tem valores oficiais. O app lê essa página pública ao abrir e, enquanto fica aberto, a cada meia hora. A última tabela lida fica guardada no celular. Antes da primeira leitura vale a [lista da Blox Fruits Wiki em russo](https://blox-fruits.fandom.com/ru/wiki/Тир-Лист), de 28 de dezembro de 2026, que já vem no app, com o preço da loja do jogo nas 16 frutas que custam menos de 1 milhão e não estão nela. A etiqueta da aba **Trocas** abre a lista inteira, com o botão de atualizar na hora.
- **Estoque da loja**: vem da [página de estoque do Vulcan](https://vulcanvalues.com/stock). O app lê essa página pública a cada 2 horas, logo depois de as lojas mudarem, mesmo fechado, e também enquanto você olha a loja. Gasta uns 5 MB de internet por mês. Se o site sair do ar ou mudar, ficam só o contador e o histórico. Às vezes o site para por algumas horas e deixa de ver uma troca: aí o app mostra "Site atrasado" no lugar das frutas, em vez de ficar esperando, e volta sozinho quando o site voltar.
- **Histórico da loja normal**: o de 2026 já vem no app e é do [histórico da Blox Fruits Wiki](https://blox-fruits.fandom.com/wiki/History_of_Stock), anotado por fãs. Faltam nele algumas trocas que ninguém anotou, e o app mostra onde estão esses buracos. Desde a instalação, é o próprio app que anota.
- **Histórico da Miragem**: ninguém publica. O app começa com a última vez de cada fruta, segundo o Vulcan, e daí em diante anota cada troca. Se o celular ficar desligado ou sem internet por mais de 4 horas, falta aquele pedaço.
- **Chance na loja**: é contada nesse histórico, e vai ficando mais certa com o tempo. O jogo não divulga as chances, nem as da loja, nem as do giro. Cada troca é um sorteio novo: uma fruta sumida há muito tempo não tem mais chance por isso.
- **Limite de 40% nas trocas**: é o que a comunidade observou, não uma regra publicada pelo jogo.

## Instalar

1. Baixe no celular o arquivo [`apk/gerenciador-de-contas.apk`](apk/gerenciador-de-contas.apk) (Android 8 ou mais novo).
2. Abra o arquivo. Se o Android pedir, permita instalar apps dessa fonte. O Play Protect pode avisar que não conhece o app, porque ele não vem da Play Store.
3. No primeiro **Feito** ou **Ir fazer**, aceite as notificações.
4. Para a pergunta abrir por cima do jogo, aceite a **janelinha** que o app oferece no primeiro **Ir fazer** (ou em **Ajustes → Janelinha por cima do jogo**). Sem ela, a pergunta abre na frente do jogo.

**O Android não deixou ativar a janelinha?** O Android 15 e mais novos bloqueiam essa permissão em apps instalados por arquivo: a opção fica cinza e, ao tocar nela, aparece “O app não recebeu a permissão de acesso” ou “Configuração restrita”. Toque na opção mesmo assim e feche o aviso. Depois abra as informações do app, toque nos três pontinhos, em **Permitir configurações restritas**, e ative de novo. A explicação oficial está na [Ajuda do Android](https://support.google.com/android/answer/12623953?hl=pt-BR).

**O celular disse que o desenvolvedor não é verificado?** Desde setembro de 2026 o Android está apertando essa regra no Brasil. Para liberar, ative as opções do desenvolvedor, abra **Configurações → Sistema → Opções do desenvolvedor** e ligue **Permitir apps de desenvolvedores não verificados**. O Google exige uma espera de 24 horas, só na primeira vez; depois é só tocar em **Instalar mesmo assim**. O passo a passo oficial está na [Ajuda do Android](https://support.google.com/android/answer/17588095?hl=pt-BR).

Se os avisos atrasarem, abra **Ajustes** (a engrenagem na aba Contas) e ative **Bateria sem restrição**. Em celulares Xiaomi, Redmi e Poco, ative também o **Início automático** nas informações do app.

> [!IMPORTANT]
> Desinstalar o app apaga as contas. Antes de trocar de celular ou desinstalar, use **Ajustes → Salvar cópia**. Sem a senha da cópia, o arquivo não abre.

## Mexer no código

Kotlin, Jetpack Compose e Room. Precisa do JDK 21 e do Android SDK 36.

```bash
./gradlew assembleDebug          # APK de teste
./gradlew testDebugUnitTest      # testes
./gradlew testDebugUnitTest --tests '*ScreensTest' -Pscreenshots   # fotos das telas em app/build/screens
```

**Fruta nova no jogo:** coloque a imagem em `app/src/main/res/drawable-nodpi/fruit_<id>.webp` e adicione uma linha em [`FruitCatalog.kt`](app/src/main/java/com/gerenciadordecontas/domain/FruitCatalog.kt).

**Gamepass novo no jogo:** coloque a imagem em `app/src/main/res/drawable-nodpi/pass_<nome>.webp`, o texto em `strings.xml`, uma linha em [`GamePass.kt`](app/src/main/java/com/gerenciadordecontas/domain/GamePass.kt) e o endereço dele no site do Vulcan em [`ValuesPage.kt`](app/src/main/java/com/gerenciadordecontas/data/ValuesPage.kt).

**Valores de troca:** o app busca os novos sozinho. Os que já vêm nele, para antes da primeira leitura, estão em [`ValueList.kt`](app/src/main/java/com/gerenciadordecontas/domain/ValueList.kt), com a data.

**Histórico da loja:** o que já vem no app está em [`stock_history.txt`](app/src/main/res/raw/stock_history.txt). Para trazer o mais novo da wiki, rode `python3 -I scripts/stock_history.py` antes de compilar.

**Versão nova:** aumente `versionCode` e `versionName` em `app/build.gradle.kts` e rode `./gradlew assembleRelease`. Para a atualização instalar por cima da versão antiga sem perder os dados, ela precisa ser assinada com a mesma chave. A chave não está aqui, porque o repositório é público: coloque `gerenciador-de-contas.jks` e `keystore.properties` na raiz do projeto antes de compilar.

## Créditos

Projeto de fã, sem ligação com o Roblox ou com a Gamer Robot. As imagens das frutas e dos gamepasses pertencem aos criadores do Blox Fruits e vieram da [Blox Fruits Wiki](https://blox-fruits.fandom.com/wiki/Blox_Fruits). Os preços, os ataques e a explicação dos gamepasses (traduzidos e resumidos) e o histórico da loja também são da wiki. O estoque da loja e a tabela de valores que se atualizam sozinhos vêm do [Vulcan](https://vulcanvalues.com), que também não tem ligação com este app. Os valores de troca que já vêm no app são uma adaptação da lista [Тир-Лист](https://blox-fruits.fandom.com/ru/wiki/Тир-Лист), feita por Mirozvorec1 e OswinDeira na wiki em russo. Os dados das duas wikis são de dezembro de 2026 e estão sob a licença [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/deed.pt-br), que vale também para a tabela de valores e para o histórico da loja deste repositório.

Fontes [Rubik](https://github.com/googlefonts/rubik) e [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) (OFL), ícones [Material Symbols](https://github.com/google/material-design-icons) (Apache 2.0).
