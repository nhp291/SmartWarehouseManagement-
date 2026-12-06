import { useEffect, useState } from 'react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';
import {
  fetchEcosystemHealth,
  type EcosystemHealthResponse,
} from '@/lib/api';

function StatusBadge({ status }: { status?: string }) {
  const isUp = status === 'UP';
  return (
    <Badge variant={isUp ? 'default' : 'destructive'}>
      {status ?? 'UNKNOWN'}
    </Badge>
  );
}

export function App() {
  const [health, setHealth] = useState<EcosystemHealthResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    fetchEcosystemHealth()
      .then((data) => {
        if (!cancelled) {
          setHealth(data);
          setError(null);
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setHealth(null);
          setError(err instanceof Error ? err.message : 'Unable to reach Backend');
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, []);

  async function handleRecheck() {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchEcosystemHealth();
      setHealth(data);
    } catch (err) {
      setHealth(null);
      setError(err instanceof Error ? err.message : 'Unable to reach Backend');
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="min-h-screen bg-background text-foreground p-8 flex items-center justify-center">
      <div className="w-full max-w-3xl space-y-6">
        <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-3xl font-bold tracking-tight">
              ISCMS Environment Ready
            </h1>
            <p className="text-muted-foreground text-sm">
              Modular Monolith (Spring Boot 3.3 + MySQL 8) &amp; Independent AI Service (FastAPI)
            </p>
          </div>
          <Button onClick={() => void handleRecheck()} disabled={loading}>
            {loading ? 'Checking...' : 'Re-check Services'}
          </Button>
        </div>

        {error && (
          <Card className="border-destructive/50">
            <CardHeader>
              <CardTitle className="text-destructive text-base">
                Backend Connection Error
              </CardTitle>
              <CardDescription>{error}</CardDescription>
            </CardHeader>
          </Card>
        )}

        <div className="grid gap-4 sm:grid-cols-3">
          <Card>
            <CardHeader className="pb-2">
              <CardDescription>Spring Boot Backend</CardDescription>
              <CardTitle className="text-lg flex items-center justify-between">
                <span>:8080</span>
                <StatusBadge status={health?.status ?? (error ? 'DOWN' : undefined)} />
              </CardTitle>
            </CardHeader>
            <CardContent className="text-xs text-muted-foreground">
              Java 21 · Spring Security · JPA
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-2">
              <CardDescription>MySQL 8 Database</CardDescription>
              <CardTitle className="text-lg flex items-center justify-between">
                <span>:3306</span>
                <StatusBadge status={health?.database.status} />
              </CardTitle>
            </CardHeader>
            <CardContent className="text-xs text-muted-foreground">
              Transactional Storage (iscms_db)
            </CardContent>
          </Card>

          <Card>
            <CardHeader className="pb-2">
              <CardDescription>FastAPI AI Service</CardDescription>
              <CardTitle className="text-lg flex items-center justify-between">
                <span>:8000</span>
                <StatusBadge status={health?.aiService.status} />
              </CardTitle>
            </CardHeader>
            <CardContent className="text-xs text-muted-foreground">
              Python 3.12 · Pandas · scikit-learn
            </CardContent>
          </Card>
        </div>
      </div>
    </main>
  );
}

export default App;
