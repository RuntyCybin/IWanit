<script setup>
import { onMounted, ref } from 'vue'
import NavBar from '../components/NavBar.vue'
import { sellerId, token } from '../auth'

const API = '/api'

const offers = ref([])
const loading = ref(false)
const error = ref('')

async function fetchOffers() {
  if (!sellerId.value) return

  loading.value = true
  error.value = ''

  try {
    const res = await fetch(`${API}/v1/offers/seller/${sellerId.value}`, {
      headers: { Authorization: `Bearer ${token.value}` },
    })

    if (!res.ok) {
      error.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    offers.value = await res.json()
  } catch (e) {
    error.value = 'No se pudo contactar la API'
  } finally {
    loading.value = false
  }
}

onMounted(fetchOffers)

function formatPrice(price) {
  return price.toLocaleString('es-ES', { style: 'currency', currency: 'EUR' })
}

const editingId = ref(null)
const editPrice = ref('')
const editDescription = ref('')
const saving = ref(false)
const saveError = ref('')

// Cada hueco guarda la imagen final como data URL base64 (el mismo formato
// que FileReader.readAsDataURL produce y que el backend acepta en
// OfferRequestDto.images), asi que sirve a la vez de preview y de payload.
const MAX_OFFER_IMAGES = 4
// Mismo limite que OfferRequestDto.MAX_IMAGE_BYTES en el backend
const MAX_OFFER_IMAGE_BYTES = 900 * 1024
const editOfferImages = ref(Array(MAX_OFFER_IMAGES).fill(null))
const editOfferImageInputs = ref([])
const editOfferImageError = ref('')

function setEditOfferImageInput(el, index) {
  editOfferImageInputs.value[index] = el
}

function pickEditOfferImage(index) {
  editOfferImageInputs.value[index]?.click()
}

function onEditOfferImageChange(event, index) {
  const file = event.target.files?.[0]
  if (!file) return

  if (file.size > MAX_OFFER_IMAGE_BYTES) {
    editOfferImageError.value = `"${file.name}" pesa mas de 900 KB`
    event.target.value = ''
    return
  }
  editOfferImageError.value = ''

  const reader = new FileReader()
  reader.onload = () => {
    editOfferImages.value[index] = reader.result
  }
  reader.readAsDataURL(file)
}

function removeEditOfferImage(index) {
  editOfferImages.value[index] = null

  if (editOfferImageInputs.value[index]) {
    editOfferImageInputs.value[index].value = ''
  }
}

function clearEditOfferImages() {
  editOfferImages.value = Array(MAX_OFFER_IMAGES).fill(null)
  editOfferImageError.value = ''
}

function startEdit(offer) {
  editingId.value = offer.id
  editPrice.value = offer.price
  editDescription.value = offer.description
  saveError.value = ''

  const currentImages = offer.images ?? []
  editOfferImages.value = Array.from(
    { length: MAX_OFFER_IMAGES },
    (_, index) => currentImages[index] ?? null,
  )
}

function cancelEdit() {
  editingId.value = null
  saveError.value = ''
  clearEditOfferImages()
}

async function saveEdit(offer) {
  saving.value = true
  saveError.value = ''

  const body = {
    name: offer.name,
    description: editDescription.value,
    price: Number(editPrice.value),
    articleId: offer.articleId,
    sellerId: Number(sellerId.value),
    images: editOfferImages.value.filter((image) => image),
  }

  try {
    const res = await fetch(`${API}/v1/offers/${offer.id}`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token.value}`,
      },
      body: JSON.stringify(body),
    })

    if (!res.ok) {
      saveError.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    offer.description = editDescription.value
    offer.price = Number(editPrice.value)
    offer.images = editOfferImages.value.filter((image) => image)
    editingId.value = null
    clearEditOfferImages()
  } catch (e) {
    saveError.value = 'No se pudo contactar la API'
  } finally {
    saving.value = false
  }
}

const deletingId = ref(null)
const deleteError = ref('')

async function deleteOffer(offer) {
  deletingId.value = offer.id
  deleteError.value = ''

  try {
    const res = await fetch(`${API}/v1/offers/${offer.id}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${token.value}` },
    })

    if (!res.ok) {
      deleteError.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    offers.value = offers.value.filter((o) => o.id !== offer.id)
  } catch (e) {
    deleteError.value = 'No se pudo contactar la API'
  } finally {
    deletingId.value = null
  }
}
</script>

<template>
  <div class="min-h-screen bg-slate-100">
    <NavBar />

    <main class="p-4">
      <div class="max-w-3xl mx-auto">
        <header class="mb-6">
          <h1 class="text-2xl font-semibold text-slate-900">Mis ofertas</h1>
          <p class="mt-1 text-sm text-slate-500">Listado de ofertas que enviaste.</p>
        </header>

        <p v-if="error" class="mb-4 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          {{ error }}
        </p>

        <p v-else-if="!loading && offers.length === 0" class="text-sm text-slate-500">
          No hay ofertas para mostrar.
        </p>

        <ul v-else class="divide-y divide-slate-200 bg-white rounded-xl shadow-sm border border-slate-200">
          <li v-for="offer in offers" :key="offer.id" class="p-4">
            <div v-if="editingId !== offer.id" class="flex items-center justify-between gap-4">
              <div>
                <h2 class="text-base font-medium text-slate-900">{{ offer.name }}</h2>
                <p class="mt-1 text-sm text-slate-500">{{ offer.description }}</p>
              </div>

              <div class="flex shrink-0 items-center gap-3">
                <p class="text-base font-semibold text-slate-900">
                  {{ formatPrice(offer.price) }}
                </p>
                <button
                  type="button"
                  class="rounded-lg bg-white px-3 py-2 text-sm font-medium text-slate-600
                         border border-slate-200 transition hover:bg-slate-50"
                  @click="startEdit(offer)"
                >
                  Editar
                </button>
                <button
                  type="button"
                  :disabled="deletingId === offer.id"
                  class="rounded-lg bg-white px-3 py-2 text-sm font-medium text-red-600
                         border border-slate-200 transition hover:bg-red-50 disabled:opacity-50"
                  @click="deleteOffer(offer)"
                >
                  {{ deletingId === offer.id ? 'Eliminando...' : 'Eliminar' }}
                </button>
              </div>
            </div>

            <form v-else class="space-y-3" @submit.prevent="saveEdit(offer)">
              <h2 class="text-base font-medium text-slate-900">{{ offer.name }}</h2>

              <div>
                <label class="block text-sm font-medium text-slate-700">Precio sugerido</label>
                <input
                  v-model="editPrice"
                  type="number"
                  min="0"
                  step="0.01"
                  required
                  class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                         focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
                />
              </div>

              <div>
                <label class="block text-sm font-medium text-slate-700">Mensaje</label>
                <textarea
                  v-model="editDescription"
                  rows="3"
                  required
                  class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                         focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
                ></textarea>
              </div>

              <div>
                <label class="block text-sm font-medium text-slate-700">Imagenes (opcional)</label>
                <div class="mt-1 grid grid-cols-4 gap-2">
                  <div v-for="(preview, index) in editOfferImages" :key="index" class="relative">
                    <input
                      :ref="(el) => setEditOfferImageInput(el, index)"
                      type="file"
                      accept="image/*"
                      class="hidden"
                      @change="onEditOfferImageChange($event, index)"
                    />

                    <button
                      v-if="!preview"
                      type="button"
                      class="flex h-16 w-full items-center justify-center rounded-lg border
                             border-dashed border-slate-300 text-slate-400 transition
                             hover:border-slate-400 hover:text-slate-500"
                      @click="pickEditOfferImage(index)"
                    >
                      <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="currentColor" class="h-5 w-5">
                        <path d="M12 4a1 1 0 0 1 1 1v6h6a1 1 0 1 1 0 2h-6v6a1 1 0 1 1-2 0v-6H5a1 1 0 1 1 0-2h6V5a1 1 0 0 1 1-1Z" />
                      </svg>
                    </button>

                    <div v-else class="relative h-16 w-full overflow-hidden rounded-lg border border-slate-200">
                      <img :src="preview" alt="" class="h-full w-full object-cover" />
                      <button
                        type="button"
                        class="absolute right-0.5 top-0.5 flex h-5 w-5 items-center justify-center
                               rounded-full bg-slate-900/70 text-white transition hover:bg-slate-900"
                        @click="removeEditOfferImage(index)"
                      >
                        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="currentColor" class="h-3 w-3">
                          <path d="M6.4 5 5 6.4 10.6 12 5 17.6 6.4 19 12 13.4 17.6 19 19 17.6 13.4 12 19 6.4 17.6 5 12 10.6Z" />
                        </svg>
                      </button>
                    </div>
                  </div>
                </div>
                <p class="mt-1 text-xs text-slate-500">Maximo {{ MAX_OFFER_IMAGES }} imagenes de 900 KB cada una.</p>
                <p v-if="editOfferImageError" class="mt-1 text-xs text-red-600">{{ editOfferImageError }}</p>
              </div>

              <div class="flex gap-2">
                <button
                  type="submit"
                  :disabled="saving"
                  class="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                         transition hover:bg-slate-800 disabled:opacity-50"
                >
                  {{ saving ? 'Guardando...' : 'Guardar' }}
                </button>
                <button
                  type="button"
                  class="flex-1 rounded-lg bg-white px-3 py-2 text-sm font-medium text-slate-600
                         border border-slate-200 transition hover:bg-slate-50"
                  @click="cancelEdit"
                >
                  Cancelar
                </button>
              </div>

              <p v-if="saveError" class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
                {{ saveError }}
              </p>
            </form>
          </li>
        </ul>

        <p v-if="deleteError" class="mt-4 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          {{ deleteError }}
        </p>
      </div>
    </main>
  </div>
</template>
