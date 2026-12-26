import { useSearchParams } from 'react-router-dom';
import { BellRing, ListChecks, ShoppingCart } from 'lucide-react';
import { useMe } from '@/app/providers/AuthProvider';
import { Button, LinkButton } from '@/design-system';
import { AuthLayout } from '@/features/auth';
import { isApiError } from '@/lib/errors/ApiError';
import { errorMessage } from '@/lib/errors/messages';
import { leaveTo } from '../api/leaveTo';
import { useAuthorizeAlexa } from '../api/queries';
import styles from '../components/voice.module.css';

const ICON = { size: 20, strokeWidth: 1.75, 'aria-hidden': true } as const;

/**
 * Account linking consent (ADR 0035). The Alexa app opens it with the OAuth 2.0 parameters; the
 * server checks them and says where to go back to, so this page never follows an address itself.
 */
export function LinkAlexaPage() {
  const me = useMe();
  const [params] = useSearchParams();
  const authorize = useAuthorizeAlexa();
  const clientId = params.get('client_id');
  const redirectUri = params.get('redirect_uri');
  const state = params.get('state');

  if (params.get('response_type') !== 'code' || !clientId || !redirectUri || !state)
    return (
      <AuthLayout documentTitle="Link Alexa" title="Start in the Alexa app">
        <p className={`t-body ${styles.text}`}>To link HOMI, open the Alexa app, find the HOMI skill and choose Enable.</p>
        <LinkButton to="/home">Go to Home</LinkButton>
      </AuthLayout>
    );

  const invalid = isApiError(authorize.error) && authorize.error.code === 'VALIDATION_FAILED';
  return (
    <AuthLayout documentTitle="Link Alexa" title="Link Alexa to HOMI?" subtitle={`You're signed in as ${me.email}`}>
      <p className={`t-body ${styles.text}`}>Alexa will be able to:</p>
      <ul className={styles.list}>
        <li>
          <BellRing {...ICON} /> Add reminders to your tasks
        </li>
        <li>
          <ListChecks {...ICON} /> Read out your tasks for today
        </li>
        <li>
          <ShoppingCart {...ICON} /> Add items to {me.household?.name ?? 'your household'}'s shopping list
        </li>
      </ul>
      <p className={`t-small t-secondary ${styles.text}`}>Anyone who can talk to your Alexa can do these. You can unlink it in Settings at any time.</p>
      {authorize.error ? (
        <p className={`t-small ${styles.error}`} role="alert">
          {invalid ? "This link request isn't valid. Go back to the Alexa app and start again." : errorMessage(authorize.error)}
        </p>
      ) : null}
      <Button
        variant="primary"
        size="lg"
        fullWidth
        loading={authorize.isPending || authorize.isSuccess}
        onClick={() => authorize.mutate({ clientId, redirectUri, state }, { onSuccess: ({ redirectUrl }) => leaveTo(redirectUrl) })}
      >
        Link Alexa
      </Button>
      <LinkButton to="/home">Cancel</LinkButton>
    </AuthLayout>
  );
}
