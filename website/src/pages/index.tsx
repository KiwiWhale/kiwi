import Link from '@docusaurus/Link';
import Translate, { translate } from '@docusaurus/Translate';
import useBaseUrl from '@docusaurus/useBaseUrl';
import CodeBlock from '@theme/CodeBlock';
import Layout from '@theme/Layout';
import type { ReactNode } from 'react';
import styles from './index.module.css';

const sample = `@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Dice {
    @Command("roll", "Roll dice")
    fun roll(@Range(min = 1, max = 10) count: Int = 1) =
        List(count) { (1..6).random() }.joinToString()
}`;

type Feature = { tag: string; title: string; text: string };

function features(): Feature[] {
  return [
    {
      tag: '@Component',
      title: translate({ id: 'home.di.title', message: 'Dependency injection' }),
      text: translate({ id: 'home.di.text', message: 'Package scanning and constructor injection, the way you know it from Spring.' }),
    },
    {
      tag: '@Command',
      title: translate({ id: 'home.cmd.title', message: 'Slash commands' }),
      text: translate({ id: 'home.cmd.text', message: 'Parameters become options. Autocomplete, permissions and cooldowns included.' }),
    },
    {
      tag: '@Button',
      title: translate({ id: 'home.ui.title', message: 'Components and modals' }),
      text: translate({ id: 'home.ui.text', message: 'Buttons, select menus and modals that route to plain functions.' }),
    },
    {
      tag: '@Subscribe',
      title: translate({ id: 'home.events.title', message: 'Typed events' }),
      text: translate({ id: 'home.events.text', message: 'Declare the event you want. kiwi asks Discord for the intents it needs.' }),
    },
    {
      tag: '@Config',
      title: translate({ id: 'home.cfg.title', message: 'Typed configuration' }),
      text: translate({ id: 'home.cfg.text', message: 'Settings bound to data classes, with defaults and clear errors.' }),
    },
    {
      tag: 'kiwi-voice',
      title: translate({ id: 'home.voice.title', message: 'Voice' }),
      text: translate({ id: 'home.voice.text', message: 'Play and record with end-to-end encryption. Java 22 or newer.' }),
    },
  ];
}

export default function Home(): ReactNode {
  const tagline = translate({ id: 'home.tagline', message: 'Discord bots, made simple.' });
  return (
    <Layout description={tagline}>
      <header className={styles.hero}>
        <img className={styles.mark} src={useBaseUrl('img/logo.svg')} alt="" />
        <h1 className={styles.title}>KIWI</h1>
        <p className={styles.tagline}>{tagline}</p>
        <p className={styles.boot}>
          &gt; MyBot started in 42 ms
          <span className={styles.cursor} />
        </p>
        <div className={styles.buttons}>
          <Link className={styles.primary} to="/docs/getting-started">
            <Translate id="home.start">Get started</Translate>
          </Link>
          <Link to="/docs">
            <Translate id="home.learn">What is kiwi?</Translate>
          </Link>
        </div>
      </header>
      <main className="container margin-vert--xl">
        <section className={styles.features}>
          {features().map(({ tag, title, text }) => (
            <article key={tag} className={styles.card}>
              <code>{tag}</code>
              <h2>{title}</h2>
              <p>{text}</p>
            </article>
          ))}
        </section>
        <section className={styles.sample}>
          <CodeBlock language="kotlin">{sample}</CodeBlock>
        </section>
      </main>
    </Layout>
  );
}
