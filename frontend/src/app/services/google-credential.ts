export function obterIdentidadeGoogle(credential: string): string | null {
  try {
    const partes = credential.split('.');

    if (partes.length !== 3) {
      return null;
    }

    const base64 = partes[1]
      .replace(/-/g, '+')
      .replace(/_/g, '/');

    const preenchido = base64.padEnd(
      Math.ceil(base64.length / 4) * 4,
      '='
    );

    const bytes = Uint8Array.from(
      atob(preenchido),
      caractere => caractere.charCodeAt(0)
    );

    const dados = JSON.parse(
      new TextDecoder().decode(bytes)
    );

    if (
      typeof dados.sub !== 'string' ||
      !dados.sub.trim() ||
      typeof dados.email !== 'string' ||
      !dados.email.trim()
    ) {
      return null;
    }

    return JSON.stringify([
      dados.sub,
      dados.email.trim().toLowerCase()
    ]);
  } catch {
    return null;
  }
}

export function desabilitarSelecaoGoogle(): void {
  try {
    const googleWindow = window as Window & {
      google?: {
        accounts?: {
          id?: {
            disableAutoSelect?: () => void;
          };
        };
      };
    };

    googleWindow.google?.accounts?.id?.disableAutoSelect?.();
  } catch {
    return;
  }
}