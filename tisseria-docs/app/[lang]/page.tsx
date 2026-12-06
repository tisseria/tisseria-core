import { DevelopersHome } from '@/components/developers-home';

export default async function HomePage(props: { params: Promise<{ lang: string }> }) {
  const { lang } = await props.params;
  return <DevelopersHome lang={lang} />;
}
