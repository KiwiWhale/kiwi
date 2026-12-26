import Link from '@docusaurus/Link';
import Translate, { translate } from '@docusaurus/Translate';
import useBaseUrl from '@docusaurus/useBaseUrl';
import CodeBlock from '@theme/CodeBlock';
import Layout from '@theme/Layout';
import type { ReactNode } from 'react';

const sample = `@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Commands {
    @Command("ping")
    fun ping() = "pong"
}`;

export default function Home(): ReactNode {
  const tagline = translate({ id: 'home.tagline', message: 'Discord bots, made simple.' });
  return (
    <Layout title="kiwi" description={tagline}>
      <header className="hero hero--kiwi">
        <div className="container text--center">
          <img src={useBaseUrl('img/banner.svg')} alt={`kiwi: Discord bots, made simple.`} />
          <p className="hero__subtitle">{tagline}</p>
          <Link className="button button--primary button--lg" to="/docs/getting-started">
            <Translate id="home.start">Get started</Translate>
          </Link>
        </div>
      </header>
      <main className="container margin-vert--lg">
        <CodeBlock language="kotlin">{sample}</CodeBlock>
      </main>
    </Layout>
  );
}
