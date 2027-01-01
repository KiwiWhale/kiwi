import useDocusaurusContext from '@docusaurus/useDocusaurusContext';
import Link from '@docusaurus/Link';
import Translate, {translate} from '@docusaurus/Translate';
import CodeBlock from '@theme/CodeBlock';
import Layout from '@theme/Layout';
import {type ReactNode, useState} from 'react';
import Demo from '../components/Demo';
import WalkingKiwi from '../components/WalkingKiwi';
import styles from './index.module.css';


// The lettering is the one from the banner, static/img/banner.svg.
const wordmark = 'M98.08 176V75.2h18.144v55.728h2.592l23.616-26.352h23.616l-32.976 34.56L167.2 176h-23.328l-25.056-28.368h-2.592V176Zm78.2 0v-71.424h18.144V176Zm9.072-79.776q-4.896 0-8.28-3.168t-3.384-8.352 3.384-8.352 8.28-3.168q5.04 0 8.352 3.168t3.312 8.352-3.312 8.352-8.352 3.168M217.34 176l-10.08-71.424h18l6.336 59.184h2.592l9.216-59.184h29.088l9.216 59.184h2.592l6.336-59.184h18L298.556 176H268.46l-9.216-59.184h-2.592L247.436 176Zm104.14 0v-71.424h18.144V176Zm9.072-79.776q-4.896 0-8.28-3.168t-3.384-8.352 3.384-8.352 8.28-3.168q5.04 0 8.352 3.168t3.312 8.352-3.312 8.352-8.352 3.168';

type Feature = { title: string; text: string; code: string };

function features(): Feature[] {
  return [
    {
      title: translate({ id: 'home.cmd.title', message: 'Slash commands' }),
      text: translate({ id: 'home.cmd.text', message: 'Parameters become options. Autocomplete, permissions and cooldowns are one annotation away.' }),
      code: `@Command("ping")
fun ping() = "pong"`,
    },
    {
      title: translate({ id: 'home.confirm.title', message: 'Asks before it acts' }),
      text: translate({ id: 'home.confirm.text', message: 'One annotation puts confirm and cancel buttons in front of a command.' }),
      code: `@Confirm("Really delete?")
fun wipe() = "Gone."`,
    },
    {
      title: translate({ id: 'home.music.title', message: 'Music' }),
      text: translate({ id: 'home.music.text', message: 'A queue player built in, or a Lavalink server.' }),
      code: `player.play(track)
player.loop = LoopMode.QUEUE`,
    },
    {
      title: translate({ id: 'home.di.title', message: 'Dependency injection' }),
      text: translate({ id: 'home.di.text', message: 'kiwi scans your package and passes each class what its constructor asks for.' }),
      code: `@Component
class Commands(private val scores: ScoreService)`,
    },
    {
      title: translate({ id: 'home.events.title', message: 'Typed events' }),
      text: translate({ id: 'home.events.text', message: 'The parameter type picks the event.' }),
      code: `@Subscribe
fun on(event: MemberJoin) {}`,
    },
    {
      title: translate({ id: 'home.cfg.title', message: 'Configuration' }),
      text: translate({ id: 'home.cfg.text', message: 'Settings arrive as data classes, with defaults.' }),
      code: `@Config("shop")
data class Shop(val price: Int = 100)`,
    },
    {
      title: translate({ id: 'home.task.title', message: 'Scheduling' }),
      text: translate({ id: 'home.task.text', message: 'Intervals or cron schedules, run as coroutines.' }),
      code: `@Cron("0 9 * * *")
fun goodMorning() {}`,
    },
    {
      title: translate({ id: 'home.error.title', message: 'Errors in one place' }),
      text: translate({ id: 'home.error.text', message: 'Throw from a handler and one @ExceptionHandler answers.' }),
      code: `@ExceptionHandler
fun oops(e: Exception) = "Oops!"`,
    },
    {
      title: translate({ id: 'home.lang.title', message: 'Translations' }),
      text: translate({ id: 'home.lang.text', message: 'Add language files and each user is answered in theirs.' }),
      code: `context.t("greet", "name" to name)`,
    },
    {
      title: translate({ id: 'home.bus.title', message: 'Component events' }),
      text: translate({ id: 'home.bus.text', message: 'Say that something happened without depending on who listens.' }),
      code: `@EventListener
fun on(event: LevelUp) {}`,
    },
  ];
}

type Module = { name: string; text: string; needs: string; to: string; test?: boolean };

function modules(): Module[] {
  return [
    { name: 'kiwi-discord', needs: 'Java 21', to: '/docs/commands', text: translate({ id: 'mod.discord', message: 'Commands, components, events and the Discord API.' }) },
    { name: 'kiwi-data', needs: 'Java 21', to: '/docs/store#database', text: translate({ id: 'mod.data', message: 'Queries, transactions and migrations over JDBC.' }) },
    { name: 'kiwi-exposed', needs: 'Java 21', to: '/docs/exposed', text: translate({ id: 'mod.exposed', message: 'Exposed DSL and DAO with a HikariCP pool.' }) },
    { name: 'kiwi-dashboard', needs: 'Java 21', to: '/docs/dashboard', text: translate({ id: 'mod.dashboard', message: 'A web page where server managers edit settings.' }) },
    { name: 'kiwi-voice', needs: 'Java 22, libdave', to: '/docs/voice', text: translate({ id: 'mod.voice', message: 'Play and record with end-to-end encryption.' }) },
    { name: 'kiwi-lavalink', needs: 'Lavalink 4', to: '/docs/voice#music', text: translate({ id: 'mod.lavalink', message: 'Music through a Lavalink server.' }) },
    { name: 'kiwi-devtools', needs: 'Java 21', to: '/docs/devtools', text: translate({ id: 'mod.devtools', message: 'Restarts the bot after a build while developing.' }) },
    { name: 'kiwi-test', needs: 'Java 21', to: '/docs/testing', test: true, text: translate({ id: 'mod.test', message: 'Run your handlers without connecting to Discord.' }) },
  ];
}

function Setup() {
  const version = useDocusaurusContext().siteConfig.customFields!.version as string;
  const [chosen, setChosen] = useState(['kiwi-discord', 'kiwi-test']);
  const all = modules();
  const guide = translate({ id: 'mod.guide', message: 'Guide' });
  const dependencies = all
    .filter((module) => chosen.includes(module.name))
    .map((module) => `    ${module.test ? 'testImplementation' : module.name === 'kiwi-devtools' ? 'runtimeOnly' : 'implementation'}("io.github.kiwiwhale.kiwi:${module.name}:${version}")`);

  return (
    <div className={styles.setup}>
      <ul className={styles.modules}>
        {all.map((module) => {
          const required = module.name === 'kiwi-discord';
          return (
            <li key={module.name}>
              <label>
                <input
                  type="checkbox"
                  checked={chosen.includes(module.name)}
                  disabled={required}
                  onChange={(event) =>
                    setChosen((old) => (event.target.checked ? [...old, module.name] : old.filter((name) => name !== module.name)))
                  }
                />
                <span>
                  <code>
                    {module.name}
                    {module.needs !== 'Java 21' && <small>{module.needs}</small>}
                  </code>
                  {module.text}
                </span>
              </label>
              <Link to={module.to} aria-label={`${module.name}: ${guide}`}>
                {guide}
              </Link>
            </li>
          );
        })}
      </ul>
      <div className={styles.build}>
        <CodeBlock language="kotlin" title="build.gradle.kts">
          {`repositories {
    mavenCentral()
}

dependencies {
${dependencies.join('\n')}
}`}
        </CodeBlock>
        <p>
          <Translate id="mod.java">Java 21 or newer. Tick a module to add its line.</Translate>
        </p>
      </div>
    </div>
  );
}

export default function Home(): ReactNode {
  const tagline = translate({ id: 'home.tagline', message: 'Discord bots, made simple.' });
  return (
    <Layout description={tagline}>
      <header className={styles.hero}>
        <div className={`container ${styles.intro}`}>
          <div>
            <h1>
              <svg className={styles.wordmark} viewBox="96 72 250 106" role="img" aria-label="kiwi">
                <path fill="currentColor" d={wordmark} />
              </svg>
            </h1>
            <p className={styles.tagline}>{tagline}</p>
            <p className={styles.lead}>
              <Translate id="home.lead">
                Write a Kotlin function. kiwi turns it into a slash command, a button or an event handler.
              </Translate>
            </p>
            <p className={styles.speed}>
              <Translate id="home.speed">Fast to write. Fast to start.</Translate>
            </p>
            <div className={styles.actions}>
              <Link className={styles.primary} to="/docs/getting-started">
                <Translate id="home.start">Get started</Translate>
              </Link>
              <Link className={styles.secondary} href="https://github.com/KiwiWhale/kiwi">
                GitHub
              </Link>
            </div>
          </div>
          <WalkingKiwi className={styles.bird} />
        </div>
      </header>

      <main>
        <section className={`container ${styles.demo}`}>
          <Demo />
        </section>

        <section className={`container ${styles.section}`}>
          <h2>
            <Translate id="home.features">What kiwi does for you</Translate>
          </h2>
          <div className={styles.features}>
            {features().map(({ title, text, code }) => (
              <article key={title}>
                <CodeBlock language="kotlin">{code}</CodeBlock>
                <h3>{title}</h3>
                <p>{text}</p>
              </article>
            ))}
          </div>
        </section>

        <section className={`container ${styles.section}`}>
          <h2>
            <Translate id="home.modules">Add only what your bot needs</Translate>
          </h2>
          <Setup />
        </section>
      </main>
    </Layout>
  );
}
