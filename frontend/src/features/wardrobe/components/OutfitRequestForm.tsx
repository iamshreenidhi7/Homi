import { Sparkles } from 'lucide-react';
import { Button, TextField } from '@/design-system';
import { useSessionState } from '@/lib/hooks/useSessionState';
import styles from './wardrobe.module.css';

/** The request box. It keeps its own text, so typing doesn't redraw the outfit cards. */
export function OutfitRequestForm({ loading, onAsk }: { loading: boolean; onAsk: (text: string) => void }) {
  const [text, setText] = useSessionState('outfits.text', '');
  return (
    <form
      className={styles.ask}
      onSubmit={(e) => {
        e.preventDefault();
        onAsk(text.trim());
      }}
    >
      <TextField label="What are you dressing for?" placeholder="e.g. Office party tomorrow, something red and comfy" maxLength={200} value={text} onChange={(e) => setText(e.target.value)} />
      <Button type="submit" variant="primary" icon={Sparkles} loading={loading}>
        Get outfits
      </Button>
    </form>
  );
}
