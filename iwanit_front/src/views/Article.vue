<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import NavBar from '../components/NavBar.vue'
import { role, token, buyerId, sellerId } from '../auth'

const props = defineProps({
  id: { type: String, required: true },
})

const router = useRouter()

const API = '/api'

const title = ref('')
const content = ref('')
const price = ref('')

const loading = ref(false)
const saving = ref(false)
const saved = ref(false)
const error = ref('')

async function fetchArticle() {
  loading.value = true
  error.value = ''

  try {
    const res = await fetch(`${API}/v1/articles/${props.id}`, {
      headers: { Authorization: `Bearer ${token.value}` },
    })

    if (!res.ok) {
      error.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    const data = await res.json()
    title.value = data.title
    content.value = data.content
    price.value = data.price
  } catch (e) {
    error.value = 'No se pudo contactar la API'
  } finally {
    loading.value = false
  }
}

const offers = ref([])
const offersLoading = ref(false)
const offersError = ref('')

// Una vez que el articulo tiene alguna oferta, el buyer ya no puede
// seguir editandolo.
const hasOffers = computed(() => offers.value.length > 0)

async function fetchOffers() {
  offersLoading.value = true
  offersError.value = ''

  try {
    const res = await fetch(`${API}/v1/offers/article/${props.id}`, {
      headers: { Authorization: `Bearer ${token.value}` },
    })

    if (!res.ok) {
      offersError.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    offers.value = await res.json()
  } catch (e) {
    offersError.value = 'No se pudo contactar la API'
  } finally {
    offersLoading.value = false
  }
}

// Aceptar una oferta la registra como aceptada en el backend. La compra
// (metodo de pago/transporte) se hace mas adelante desde "Ofertas aceptadas".
const acceptingOfferId = ref(null)
const acceptOfferError = ref('')

async function acceptOffer(offer) {
  acceptingOfferId.value = offer.id
  acceptOfferError.value = ''

  const body = {
    offerId: Number(offer.id),
    articleId: Number(props.id),
  }

  try {
    const res = await fetch(`${API}/v1/accepted-offers`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token.value}`,
      },
      body: JSON.stringify(body),
    })

    if (!res.ok) {
      const message = await res.text()
      acceptOfferError.value = `La API respondio ${res.status} ${message}`
      return
    }

    router.push({ name: 'home' })
  } catch (e) {
    acceptOfferError.value = 'No se pudo contactar la API'
  } finally {
    acceptingOfferId.value = null
  }
}

const viewingImage = ref(null)

function openImage(image) {
  viewingImage.value = image
}

function closeImage() {
  viewingImage.value = null
}

const deletingOfferId = ref(null)
const deleteOfferError = ref('')

async function deleteOffer(offer) {
  deletingOfferId.value = offer.id
  deleteOfferError.value = ''

  try {
    const res = await fetch(`${API}/v1/offers/${offer.id}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${token.value}` },
    })

    if (!res.ok) {
      deleteOfferError.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    offers.value = offers.value.filter((o) => o.id !== offer.id)
  } catch (e) {
    deleteOfferError.value = 'No se pudo contactar la API'
  } finally {
    deletingOfferId.value = null
  }
}

onMounted(() => {
  fetchArticle()

  if (role.value === 'BUYER') {
    fetchOffers()
  }
})

function formatPrice(value) {
  return value.toLocaleString('es-ES', { style: 'currency', currency: 'EUR' })
}

async function submit() {
  if (!buyerId.value) {
    error.value = 'No se encontro el buyer asociado a tu cuenta.'
    return
  }

  saving.value = true
  error.value = ''
  saved.value = false

  const body = {
    title: title.value,
    content: content.value,
    price: Number(price.value),
    buyerId: Number(buyerId.value),
  }

  try {
    const res = await fetch(`${API}/v1/articles/${props.id}`, {
      method: 'PUT',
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

    saved.value = true
  } catch (e) {
    error.value = 'No se pudo contactar la API'
  } finally {
    saving.value = false
  }
}

function clear() {
  title.value = ''
  content.value = ''
  price.value = ''
  saved.value = false
  error.value = ''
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

const showOfferModal = ref(false)
const offerPrice = ref('')
const offerMessage = ref('')
const offerSaving = ref(false)
const offerError = ref('')

function makeOffer() {
  showOfferModal.value = true
}

// Cada hueco guarda la imagen como data URL base64 (el mismo formato que
// FileReader.readAsDataURL produce y que el backend acepta en
// OfferRequestDto.images), asi que sirve a la vez de preview y de payload.
const MAX_OFFER_IMAGES = 4
// Mismo limite que OfferRequestDto.MAX_IMAGE_BYTES en el backend
const MAX_OFFER_IMAGE_BYTES = 900 * 1024
const offerImages = ref(Array(MAX_OFFER_IMAGES).fill(null))
const offerImageInputs = ref([])
const offerImageError = ref('')

function setOfferImageInput(el, index) {
  offerImageInputs.value[index] = el
}

function pickOfferImage(index) {
  offerImageInputs.value[index]?.click()
}

function onOfferImageChange(event, index) {
  const file = event.target.files?.[0]
  if (!file) return

  if (file.size > MAX_OFFER_IMAGE_BYTES) {
    offerImageError.value = `"${file.name}" pesa mas de 900 KB`
    event.target.value = ''
    return
  }
  offerImageError.value = ''

  const reader = new FileReader()
  reader.onload = () => {
    offerImages.value[index] = reader.result
  }
  reader.readAsDataURL(file)
}

function removeOfferImage(index) {
  offerImages.value[index] = null

  if (offerImageInputs.value[index]) {
    offerImageInputs.value[index].value = ''
  }
}

function clearOfferImages() {
  offerImages.value = Array(MAX_OFFER_IMAGES).fill(null)
  offerImageError.value = ''
}

function closeOfferModal() {
  showOfferModal.value = false
  offerPrice.value = ''
  offerMessage.value = ''
  offerError.value = ''
  clearOfferImages()
}

async function submitOffer() {
  offerSaving.value = true
  offerError.value = ''

  const body = {
    name: `${title.value} ${sellerId.value}`,
    description: offerMessage.value,
    price: Number(offerPrice.value),
    articleId: Number(props.id),
    sellerId: Number(sellerId.value),
    images: offerImages.value.filter((image) => image),
  }

  try {
    const res = await fetch(`${API}/v1/offers`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token.value}`,
      },
      body: JSON.stringify(body),
    })

    if (!res.ok) {
      offerError.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    closeOfferModal()
    router.push({ name: 'home' })
  } catch (e) {
    offerError.value = 'No se pudo contactar la API'
  } finally {
    offerSaving.value = false
  }
}
</script>

<template>
  <div class="min-h-screen bg-slate-100">
    <NavBar />

    <main class="p-4">
      <div class="max-w-md mx-auto">
        <header class="mb-6">
          <h1 class="text-2xl font-semibold text-slate-900">Articulo</h1>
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
              :disabled="role !== 'BUYER' || hasOffers"
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900
                     disabled:bg-slate-100 disabled:text-slate-500"
            />
          </div>

          <div>
            <div class="flex items-center justify-between gap-2">
              <label class="block text-sm font-medium text-slate-700">Descripcion</label>
              <button
                v-if="role === 'BUYER'"
                type="button"
                :disabled="!title.trim() || hasOffers || generatingDescription"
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
                {{ generatingDescription ? 'Generando...' : 'Regenerar descripcion' }}
              </button>
            </div>
            <div class="relative mt-1">
              <textarea
                v-model="content"
                rows="4"
                :disabled="role !== 'BUYER' || hasOffers || generatingDescription"
                class="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm transition-opacity
                       focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900
                       disabled:bg-slate-100 disabled:text-slate-500"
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
              :disabled="role !== 'BUYER' || hasOffers"
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900
                     disabled:bg-slate-100 disabled:text-slate-500"
            />
          </div>

          <div v-if="role === 'BUYER'" class="flex gap-2">
            <button
              type="submit"
              :disabled="saving || hasOffers"
              class="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                     transition hover:bg-slate-800 disabled:opacity-50"
            >
              {{ saving ? 'Guardando...' : 'Guardar' }}
            </button>
            <button
              type="button"
              :disabled="hasOffers"
              class="flex-1 rounded-lg bg-white px-3 py-2 text-sm font-medium text-slate-600
                     border border-slate-200 transition hover:bg-slate-50 disabled:opacity-50"
              @click="clear"
            >
              Limpiar
            </button>
          </div>

          <button
            v-else-if="role === 'SELLER'"
            type="button"
            class="w-full rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                   transition hover:bg-slate-800"
            @click="makeOffer"
          >
            Hacer oferta
          </button>

          <p v-if="role === 'BUYER' && hasOffers" class="rounded-lg bg-slate-100 px-3 py-2 text-sm text-slate-600">
            Este articulo ya tiene ofertas y no se puede modificar.
          </p>

          <p v-if="saved" class="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">
            Articulo actualizado correctamente.
          </p>

          <p v-if="error" class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ error }}
          </p>
        </form>

        <div v-if="role === 'BUYER'" class="mt-6">
          <h2 class="text-lg font-semibold text-slate-900">Ofertas recibidas</h2>

          <p v-if="offersError" class="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ offersError }}
          </p>

          <p v-else-if="!offersLoading && offers.length === 0" class="mt-3 text-sm text-slate-500">
            Todavia no hay ofertas para este articulo.
          </p>

          <ul
            v-else
            class="mt-3 divide-y divide-slate-200 bg-white rounded-xl shadow-sm border border-slate-200"
          >
            <li
              v-for="offer in offers"
              :key="offer.id"
              class="p-4 flex items-center justify-between gap-4"
            >
              <div>
                <h3 class="text-base font-medium text-slate-900">{{ offer.name }}</h3>
                <p class="mt-1 text-sm text-slate-500">{{ offer.description }}</p>

                <div v-if="offer.images?.length" class="mt-2 flex gap-2">
                  <button
                    v-for="(image, index) in offer.images"
                    :key="index"
                    type="button"
                    class="h-14 w-14 shrink-0 overflow-hidden rounded-lg border border-slate-200
                           transition hover:opacity-80"
                    @click="openImage(image)"
                  >
                    <img :src="image" alt="" class="h-full w-full object-cover" />
                  </button>
                </div>
              </div>

              <div class="flex shrink-0 items-center gap-3">
                <p class="text-base font-semibold text-slate-900">
                  {{ formatPrice(offer.price) }}
                </p>

                <button
                  type="button"
                  :disabled="acceptingOfferId === offer.id"
                  class="rounded-lg bg-white px-3 py-2 text-sm font-medium text-emerald-600
                         border border-slate-200 transition hover:bg-emerald-50 disabled:opacity-50"
                  @click="acceptOffer(offer)"
                >
                  {{ acceptingOfferId === offer.id ? 'Aceptando...' : 'Aceptar' }}
                </button>
                <button
                  type="button"
                  :disabled="deletingOfferId === offer.id"
                  class="rounded-lg bg-white px-3 py-2 text-sm font-medium text-red-600
                         border border-slate-200 transition hover:bg-red-50 disabled:opacity-50"
                  @click="deleteOffer(offer)"
                >
                  {{ deletingOfferId === offer.id ? 'Eliminando...' : 'Eliminar' }}
                </button>
              </div>
            </li>
          </ul>

          <p v-if="deleteOfferError" class="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ deleteOfferError }}
          </p>

          <p v-if="acceptOfferError" class="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ acceptOfferError }}
          </p>
        </div>
      </div>
    </main>

    <div
      v-if="showOfferModal"
      class="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
      @click.self="closeOfferModal"
    >
      <div class="w-full max-w-md rounded-xl bg-white p-6 shadow-sm">
        <h2 class="text-lg font-semibold text-slate-900">{{ title }}</h2>
        <p class="mt-2 text-sm text-slate-500">{{ content }}</p>

        <form class="mt-5 space-y-4" @submit.prevent="submitOffer">
          <div>
            <label class="block text-sm font-medium text-slate-700">Precio sugerido</label>
            <input
              v-model="offerPrice"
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
              v-model="offerMessage"
              rows="3"
              required
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
            ></textarea>
          </div>

          <div>
            <label class="block text-sm font-medium text-slate-700">Imagenes (opcional)</label>
            <div class="mt-1 grid grid-cols-4 gap-2">
              <div v-for="(preview, index) in offerImages" :key="index" class="relative">
                <input
                  :ref="(el) => setOfferImageInput(el, index)"
                  type="file"
                  accept="image/*"
                  class="hidden"
                  @change="onOfferImageChange($event, index)"
                />

                <button
                  v-if="!preview"
                  type="button"
                  class="flex h-16 w-full items-center justify-center rounded-lg border
                         border-dashed border-slate-300 text-slate-400 transition
                         hover:border-slate-400 hover:text-slate-500"
                  @click="pickOfferImage(index)"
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
                    @click="removeOfferImage(index)"
                  >
                    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="currentColor" class="h-3 w-3">
                      <path d="M6.4 5 5 6.4 10.6 12 5 17.6 6.4 19 12 13.4 17.6 19 19 17.6 13.4 12 19 6.4 17.6 5 12 10.6Z" />
                    </svg>
                  </button>
                </div>
              </div>
            </div>
            <p class="mt-1 text-xs text-slate-500">Maximo {{ MAX_OFFER_IMAGES }} imagenes de 900 KB cada una.</p>
            <p v-if="offerImageError" class="mt-1 text-xs text-red-600">{{ offerImageError }}</p>
          </div>

          <div class="flex gap-2">
            <button
              type="submit"
              :disabled="offerSaving"
              class="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                     transition hover:bg-slate-800 disabled:opacity-50"
            >
              {{ offerSaving ? 'Enviando...' : 'Enviar oferta' }}
            </button>
            <button
              type="button"
              class="flex-1 rounded-lg bg-white px-3 py-2 text-sm font-medium text-slate-600
                     border border-slate-200 transition hover:bg-slate-50"
              @click="closeOfferModal"
            >
              Cancelar
            </button>
          </div>

          <p v-if="offerError" class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ offerError }}
          </p>
        </form>
      </div>
    </div>

    <div
      v-if="viewingImage"
      class="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/80 p-4"
      @click.self="closeImage"
    >
      <img :src="viewingImage" alt="" class="max-h-full max-w-full rounded-lg object-contain" />
      <button
        type="button"
        class="absolute right-4 top-4 flex h-9 w-9 items-center justify-center rounded-full
               bg-white/90 text-slate-700 transition hover:bg-white"
        @click="closeImage"
      >
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="currentColor" class="h-5 w-5">
          <path d="M6.4 5 5 6.4 10.6 12 5 17.6 6.4 19 12 13.4 17.6 19 19 17.6 13.4 12 19 6.4 17.6 5 12 10.6Z" />
        </svg>
      </button>
    </div>
  </div>
</template>
