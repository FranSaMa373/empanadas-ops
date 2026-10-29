import { apiFetch, olvidarCsrf, type Me } from '../../api/client'

export async function login(email: string, password: string): Promise<void> {
  await apiFetch<void>('/api/auth/login', {
    method: 'POST',
    // formLogin de Spring lee x-www-form-urlencoded, no JSON.
    form: { email, password },
  })

  olvidarCsrf()
}

export async function logout(): Promise<void> {
  await apiFetch<void>('/api/auth/logout', { method: 'POST' })
  olvidarCsrf()
}

export function me(): Promise<Me> {
  return apiFetch<Me>('/api/me')
}
