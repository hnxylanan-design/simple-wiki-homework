<template>
  <section v-for="section in sections" :key="section.id" class="text-section" :aria-labelledby="`${idPrefix}${section.id}`">
    <h2 :id="`${idPrefix}${section.id}`" tabindex="-1" class="serif-heading">{{ section.title }}</h2>
    <template v-for="(block, index) in section.blocks" :key="index">
      <figure v-if="block.type === 'image'" class="article-image">
        <el-image :src="block.url" :alt="block.alt" fit="contain" :preview-src-list="images" :initial-index="images.indexOf(block.url)" preview-teleported />
        <figcaption v-if="block.alt" class="meta">{{ block.alt }}</figcaption>
      </figure>
      <ul v-else-if="block.type === 'list'">
        <li v-for="(line, lineIndex) in block.lines" :key="lineIndex">
          <template v-for="(part, i) in inlineParts(line)" :key="i">
            <InternalArticleLink v-if="part.articleId" :id="part.articleId" :text="part.text" />
          <a v-else-if="part.url" :href="part.url" target="_blank" rel="noopener noreferrer">{{ part.text }}</a>
            <strong v-else-if="part.bold">{{ part.text }}</strong><template v-else>{{ part.text }}</template>
          </template>
        </li>
      </ul>
      <component :is="block.type === 'quote' ? 'blockquote' : 'p'" v-else>
        <template v-for="(part, i) in inlineParts(block.lines.join('\n'))" :key="i">
          <InternalArticleLink v-if="part.articleId" :id="part.articleId" :text="part.text" />
          <a v-else-if="part.url" :href="part.url" target="_blank" rel="noopener noreferrer">{{ part.text }}</a>
          <strong v-else-if="part.bold">{{ part.text }}</strong><template v-else>{{ part.text }}</template>
        </template>
      </component>
    </template>
  </section>
</template>

<script setup>
import { computed } from 'vue';
import InternalArticleLink from './InternalArticleLink.vue';
import { inlineParts } from '@/utils/articleBody';

const props = defineProps({
  sections: { type: Array, required: true },
  idPrefix: { type: String, default: '' }
});
const images = computed(() => props.sections.flatMap(({ blocks }) =>
  blocks.filter(({ type }) => type === 'image').map(({ url }) => url)
));
</script>

<style scoped>
.text-section { margin-block: 27px 0; }
.text-section h2 { margin-bottom: 10px; scroll-margin-top: 25px; }
.text-section :where(p, blockquote, ul) { margin-block: 0 12px; }
.text-section :where(p, li, blockquote) { white-space: pre-wrap; overflow-wrap: anywhere; }
blockquote { margin-inline: 0; padding: 9px 15px; border-left: 3px solid var(--accent); background: var(--paper-shade); }
ul { padding-inline-start: 1.5em; }
.article-image { margin: 0 0 14px; }
.article-image .el-image { max-width: 100%; line-height: 0; }
.article-image :deep(.el-image__inner) { max-height: 440px; }
</style>
