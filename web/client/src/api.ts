// The service's REST API (web/server). Only /api/info so far; the editor's calls come with
// later slices of #764.

/** What GET /api/info answers. */
export interface ServiceInfo {
  service: string;
  actions: string[];
  staticBuffersOff: boolean;
}

export async function fetchInfo(fetcher: typeof fetch = fetch): Promise<ServiceInfo> {
  const response = await fetcher('/api/info', { headers: { Accept: 'application/json' } });
  if (!response.ok) {
    throw new Error(`GET /api/info answered ${response.status}`);
  }
  return (await response.json()) as ServiceInfo;
}
