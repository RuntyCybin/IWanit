<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { buyerId, token } from '../auth'

const API = '/api'

const router = useRouter()

const title = ref('')
const content = ref('')
const price = ref('')

const error = ref('')
const loading = ref(false)

async function submit() {
  if (!buyerId.value) {
    error.value = 'No se encontro el buyer asociado a tu cuenta.'
    return
  }

  loading.value = true
  error.value = ''

  const body = {
    title: title.value,
    content: content.value,
    price: Number(price.value),
    buyerId: Number(buyerId.value),
  }

  try {
    const res = await fetch(API + '/v1/articles', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token.value}`,
      },
      body: JSON.stringify(body),
    })

    if (!res.ok) {
      error.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    router.push({ name: 'home' })
  } catch (e) {
    error.value = 'No se pudo contactar la API'
  } finally {
    loading.value = false
  }
}

function cancel() {
  router.push({ name: 'home' })
}

const generatingDescription = ref(false)
const generateDescriptionError = ref('')

// Pide al servidor una descripcion sugerida (generada con IA) a partir del
// titulo. El endpoint recibe el titulo como texto plano (@RequestBody String)
// y devuelve la descripcion tambien como texto plano.
async function generateDescription() {
  generatingDescription.value = true
  generateDescriptionError.value = ''

  try {
    const res = await fetch(`${API}/v1/articles/suggest-desc`, {
      method: 'POST',
      headers: {
        'Content-Type': 'text/plain',
        Authorization: `Bearer ${token.value}`,
      },
      body: title.value.trim(),
    })

    if (!res.ok) {
      const message = await res.text()
      generateDescriptionError.value = `La API respondio ${res.status} ${message}`
      return
    }

    content.value = (await res.text()).trim()
  } catch (e) {
    generateDescriptionError.value = 'No se pudo contactar la API'
  } finally {
    generatingDescription.value = false
  }
}
</script>

<template>
  <div class="min-h-screen bg-slate-100">
    <NavBar />

    <main class="p-4">
      <div class="max-w-md mx-auto">
        <header class="mb-6">
          <h1 class="text-2xl font-semibold text-slate-900">Crear articulo</h1>
          <p class="mt-1 text-sm text-slate-500">Cargalo para agregarlo a tu lista de deseados.</p>
        </header>

        <form
          class="bg-white rounded-xl shadow-sm border border-slate-200 p-6 space-y-4"
          @submit.prevent="submit"
        >
          <div>
            <label class="block text-sm font-medium text-slate-700">Titulo</label>
            <input
              v-model="title"
              type="text"
              required
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
            />
          </div>

          <div>
            <div class="flex items-center justify-between gap-2">
              <label class="block text-sm font-medium text-slate-700">Descripcion</label>
              <button
                type="button"
                :disabled="!title.trim() || generatingDescription"
                class="inline-flex shrink-0 items-center gap-1.5 rounded-lg bg-white px-2 py-1
                       text-xs font-medium text-slate-600 border border-slate-200 transition
                       hover:bg-slate-50 disabled:opacity-50"
                @click="generateDescription"
              >
                <svg
                  v-if="generatingDescription"
                  class="h-3 w-3 animate-spin text-slate-400"
                  viewBox="0 0 24 24"
                  fill="none"
                >
                  <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" />
                  <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" />
                </svg>
                {{ generatingDescription ? 'Generando...' : 'Generar descripcion' }}
              </button>
            </div>
            <div class="relative mt-1">
              <textarea
                v-model="content"
                rows="4"
                required
                :disabled="generatingDescription"
                class="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm transition-opacity
                       focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
                :class="{ 'opacity-0': generatingDescription }"
              ></textarea>

              <div
                v-if="generatingDescription"
                class="absolute inset-0 flex flex-col gap-2 rounded-lg border border-slate-200 bg-slate-50 p-3"
              >
                <div class="h-3 w-5/6 animate-pulse rounded bg-slate-200"></div>
                <div class="h-3 w-full animate-pulse rounded bg-slate-200" style="animation-delay: 0.15s"></div>
                <div class="h-3 w-4/6 animate-pulse rounded bg-slate-200" style="animation-delay: 0.3s"></div>
              </div>
            </div>
            <p
              v-if="generateDescriptionError"
              class="mt-2 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700"
            >
              {{ generateDescriptionError }}
            </p>
          </div>

          <div>
            <label class="block text-sm font-medium text-slate-700">Precio</label>
            <input
              v-model="price"
              type="number"
              min="0"
              step="0.01"
              required
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
            />
          </div>

          <div class="flex gap-2">
            <button
              type="submit"
              :disabled="loading"
              class="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                     transition hover:bg-slate-800 disabled:opacity-50"
            >
              {{ loading ? 'Creando...' : 'Crear' }}
            </button>
            <button
              type="button"
              class="flex-1 rounded-lg bg-white px-3 py-2 text-sm font-medium text-slate-600
                     border border-slate-200 transition hover:bg-slate-50"
              @click="cancel"
            >
              Cancelar
            </button>
          </div>

          <p v-if="error" class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ error }}
          </p>
        </form>
      </div>
    </main>
  </div>
</template>
