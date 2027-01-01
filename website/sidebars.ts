import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const category = (label: string, items: string[], collapsed = true) => ({
  type: 'category' as const,
  label,
  collapsed,
  items,
});

const sidebars: SidebarsConfig = {
  docs: [
    category('Start here', ['intro', 'getting-started', 'first-bot', 'modules', 'concepts', 'configuration'], false),
    'recipes',
    category('Commands and buttons', ['commands', 'components', 'text-commands', 'guards', 'errors'], false),
    category('Replies and messages', ['messages', 'panels']),
    category('Events and server', ['events', 'actions', 'forum', 'voice']),
    category('Saving data', ['store', 'exposed', 'dashboard']),
    category('Code and background work', ['coroutines', 'application', 'scheduling', 'plugins']),
    category('Test and run', ['testing', 'devtools', 'scaling', 'troubleshooting']),
    category('Reference', ['annotations', 'from-jda', 'upgrading', 'why']),
  ],
};

export default sidebars;
