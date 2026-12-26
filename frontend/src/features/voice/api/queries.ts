import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { AlexaAuthorization, AlexaStatus, AuthorizeAlexaRequest } from '@/api/contract';
import { api, request } from '@/lib/apiClient';
import { voiceKeys } from './queryKeys';

/** API.md §8.13. Linking finishes in the Alexa app, so the status is checked again on every visit. */
export function useAlexaStatus() {
  return useQuery({ queryKey: voiceKeys.alexa, queryFn: () => api.get<AlexaStatus>('/voice/alexa'), staleTime: 0 });
}

export function useAuthorizeAlexa() {
  return useMutation({ mutationFn: (body: AuthorizeAlexaRequest) => api.post<AlexaAuthorization>('/voice/alexa/authorization', body) });
}

export function useUnlinkAlexa() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: () => request<void>('DELETE', '/voice/alexa'),
    onSuccess: () => qc.invalidateQueries({ queryKey: voiceKeys.alexa }),
  });
}
