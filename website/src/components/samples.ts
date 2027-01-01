export type DemoId =
  | 'command' | 'autocomplete' | 'button' | 'select' | 'modal' | 'confirm' | 'event' | 'cron' | 'error' | 'language'
  | 'form' | 'ask' | 'role' | 'test';

export function words(korean: boolean) {
  return korean
    ? {
        rollHelp: '주사위를 굴립니다',
        pollHelp: '투표를 시작합니다',
        question: '오늘 저녁은 피자?',
        yes: '좋아',
        no: '싫어',
        voted: '선택: ',
        reportHelp: '문제를 신고합니다',
        report: '신고하기',
        field: '제목',
        received: '접수했습니다: ',
        fruitHelp: '과일을 고릅니다',
        fruits: ['딸기', '망고', '멜론', '바나나', '복숭아', '키위'],
        colorHelp: '색을 고릅니다',
        colorQuestion: '어떤 색이 좋아?',
        green: '초록',
        brown: '갈색',
        chose: '선택한 색: ',
        clearHelp: '최근 메시지를 지웁니다',
        clearAsk: (count: string) => `메시지 ${count}개를 지울까요?`,
        cleared: (count: string) => `${count}개를 지웠습니다.`,
        morning: '좋은 아침 ☀️',
        buyHelp: '모자를 삽니다',
        bought: '🎩 새 모자 잘 써!',
        need: (price: string) => `코인이 ${price}개 필요해.`,
        greetHelp: '인사합니다',
        bugHelp: '버그를 알려 줍니다',
        bug: '버그 신고',
        steps: '재현 방법',
        bugExample: '/ping이 두 번 답해요',
        ageHelp: '나이를 알려 줍니다',
        ageAsk: '몇 살이야?',
        ageRetry: '숫자로 알려 줘.',
        ageDone: (age: string) => `${age}살, 기억할게.`,
        roleHelp: '역할 버튼을 올립니다',
        rolePanel: '눌러서 소식 알림을 켜고 끄세요.',
        roleName: '소식',
        roleAdded: '이제 소식 역할이 있어요.',
        roleRemoved: '소식 역할을 뺐어요.',
        testName: '누른 횟수를 센다',
        pressed: (count: string) => `${count} 번 눌렸어요.`,
      }
    : {
        rollHelp: 'Roll dice',
        pollHelp: 'Start a poll',
        question: 'Pizza tonight?',
        yes: 'Yes',
        no: 'No',
        voted: 'You voted ',
        reportHelp: 'Report a problem',
        report: 'Report',
        field: 'Title',
        received: 'Received: ',
        fruitHelp: 'Pick a fruit',
        fruits: ['apple', 'banana', 'kiwi', 'mango', 'melon', 'peach'],
        colorHelp: 'Choose a color',
        colorQuestion: 'Which color do you like?',
        green: 'Green',
        brown: 'Brown',
        chose: 'You chose ',
        clearHelp: 'Delete recent messages',
        clearAsk: (count: string) => `Delete ${count} messages?`,
        cleared: (count: string) => `Deleted ${count} messages.`,
        morning: 'Good morning ☀️',
        buyHelp: 'Buy a hat',
        bought: '🎩 Enjoy your hat!',
        need: (price: string) => `You need ${price} coins.`,
        greetHelp: 'Say hello',
        bugHelp: 'Report a bug',
        bug: 'Bug report',
        steps: 'Steps',
        bugExample: '/ping answers twice',
        ageHelp: 'Tell me your age',
        ageAsk: 'How old are you?',
        ageRetry: 'A number, please.',
        ageDone: (age: string) => `${age}, noted.`,
        roleHelp: 'Post the role button',
        rolePanel: 'Press to turn news pings on or off.',
        roleName: 'News',
        roleAdded: 'You now have News.',
        roleRemoved: 'Removed News.',
        testName: 'counts presses',
        pressed: (count: string) => `Pressed ${count} times.`,
      };
}

export function samples(korean: boolean): Record<DemoId, { file: string; code: string }> {
  const w = words(korean);
  return {
    command: {
      file: 'Dice.kt',
      code: `@Component
class Dice {
    @Command("roll", "${w.rollHelp}")
    fun roll(
        @Range(min = 1, max = 10) count: Int = 1,
    ) = List(count) { (1..6).random() }.joinToString()
}`,
    },
    button: {
      file: 'Polls.kt',
      code: `@Component
class Polls {
    @Command("poll", "${w.pollHelp}")
    fun poll() = message {
        content = "${w.question}"
        row {
            button("vote:${w.yes}", "${w.yes}", ButtonStyle.SUCCESS)
            button("vote:${w.no}", "${w.no}", ButtonStyle.DANGER)
        }
    }

    @Button("vote:{choice}")
    suspend fun vote(context: ComponentContext, choice: String) {
        context.reply("${w.voted}$choice", ephemeral = true)
    }
}`,
    },
    modal: {
      file: 'Reports.kt',
      code: `@Component
class Reports {
    @Command("report", "${w.reportHelp}")
    suspend fun report(context: CommandContext) =
        context.showModal("report", "${w.report}") {
            short("title", "${w.field}")
        }

    @Modal("report")
    fun submitted(title: String) = "${w.received}$title"
}`,
    },
    event: {
      file: 'Welcome.kt',
      code: `fun main() = kiwi<MyBot> {
    intents += Intent.MESSAGE_CONTENT
}

@Component
class Welcome(private val client: DiscordClient) {
    @Subscribe
    suspend fun onMessage(event: MessageCreate) {
        if (event.message.content == "!kiwi") {
            client.send(event.message.channelId, "🥝")
        }
    }
}`,
    },
    autocomplete: {
      file: 'Fruits.kt',
      code: `@Component
class Fruits {
    private val all = listOf(${w.fruits.map((fruit) => `"${fruit}"`).join(', ')})

    @Command("fruit", "${w.fruitHelp}")
    fun fruit(name: String) = "🍽️ $name"

    @Autocomplete("fruit", "name")
    fun suggest(input: String) = all.filter { it.startsWith(input) }
}`,
    },
    select: {
      file: 'Palette.kt',
      code: `@Component
class Palette {
    @Command("color", "${w.colorHelp}")
    fun color() = message {
        content = "${w.colorQuestion}"
        stringSelect("color") {
            option("${w.green}")
            option("${w.brown}")
        }
    }

    @Select("color")
    suspend fun chosen(context: ComponentContext, values: List<String>) =
        context.update { content = "${w.chose}\${values.first()}" }
}`,
    },
    confirm: {
      file: 'Cleanup.kt',
      code: `@Component
class Cleanup(private val client: DiscordClient) {
    @RequirePermission(Permission.MANAGE_MESSAGES)
    @Command("clear", "${w.clearHelp}")
    suspend fun clear(context: CommandContext, count: Int) {
        if (!context.confirm("${w.clearAsk('${count}')}")) return
        val deleted = client.purge(context.channelId!!, count)
        context.reply("${w.cleared('${deleted}')}")
    }
}`,
    },
    cron: {
      file: 'Morning.kt',
      code: `@Component
class Morning(private val client: DiscordClient) {
    @Cron("0 9 * * MON-FRI", zone = "Asia/Seoul")
    suspend fun greet() {
        client.send("123456789012345678", "${w.morning}")
    }
}`,
    },
    error: {
      file: 'Shop.kt',
      code: `class NotEnoughCoins(val price: Int) : RuntimeException()

@Component
class Shop(private val store: Store) {
    @Command("buy", "${w.buyHelp}")
    fun buy(context: CommandContext): String {
        val key = "coins.\${context.user.id}"
        if (store.getInt(key) < 30) throw NotEnoughCoins(30)
        store.increment(key, -30)
        return "${w.bought}"
    }

    @ExceptionHandler
    fun broke(error: NotEnoughCoins) = "${w.need('${error.price}')}"
}`,
    },
    language: {
      file: 'Greeting.kt',
      code: `// lang/en.properties   greet=Hello, {name}!
// lang/ko.properties   greet={name}님, 안녕하세요!

@Component
class Greeting {
    @Command("greet", "${w.greetHelp}")
    fun greet(context: CommandContext) =
        context.t("greet", "name" to context.user.username)
}`,
    },
    form: {
      file: 'Bugs.kt',
      code: `data class Bug(
    val title: String,
    @Field("${w.steps}", long = true) val steps: String?,
)

@Component
class Bugs {
    @Command("bug", "${w.bugHelp}")
    suspend fun bug(context: CommandContext) {
        val bug = context.form<Bug>("${w.bug}") ?: return
        context.reply("${w.received}\${bug.title}")
    }
}`,
    },
    ask: {
      file: 'Age.kt',
      code: `@Component
class Age {
    @Command("age", "${w.ageHelp}")
    suspend fun age(context: CommandContext) {
        val age = context.ask("${w.ageAsk}", retry = "${w.ageRetry}") {
            it.toIntOrNull()
        } ?: return
        context.reply("${w.ageDone('$age')}")
    }
}`,
    },
    role: {
      file: 'Roles.kt',
      code: `const val NEWS = "123456789012345678"

@Component
class Roles(private val client: DiscordClient) {
    @Command("news", "${w.roleHelp}")
    fun news() = message {
        content = "${w.rolePanel}"
        row { button("news", "${w.roleName}") }
    }

    @Ephemeral
    @Button("news")
    suspend fun toggle(context: ComponentContext): String {
        val guild = context.guildId!!
        return if (NEWS in context.member!!.roleIds) {
            client.removeRole(guild, context.user.id, NEWS)
            "${w.roleRemoved}"
        } else {
            client.addRole(guild, context.user.id, NEWS)
            "${w.roleAdded}"
        }
    }
}`,
    },
    test: {
      file: 'CounterTest.kt',
      code: `class CounterTest {
    @Test
    fun \`${w.testName}\`() = kiwiTest<MyBot> {
        click("counter:add")
        val reply = click("counter:add")
        assertEquals("${w.pressed('2')}", reply.content)
    }
}`,
    },
  };
}
