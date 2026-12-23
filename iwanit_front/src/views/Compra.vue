<script setup>
import { nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { loadStripe } from '@stripe/stripe-js'
import NavBar from '../components/NavBar.vue'
import { role, token, buyerId, sellerId } from '../auth'

// Clave publicable de Stripe (segura para el frontend). Se lee de
// VITE_STRIPE_PUBLIC_KEY, definida en un .env local dentro de iwanit_front
// (Vite la inyecta en build time); usar la clave pk_test_... del sandbox.
const STRIPE_PUBLISHABLE_KEY = import.meta.env.VITE_STRIPE_PUBLIC_KEY
// Sin clave loadStripe rechaza la promesa; asi se resuelve a null y se
// muestra un error en vez de romper la pagina
const stripePromise = STRIPE_PUBLISHABLE_KEY
  ? loadStripe(STRIPE_PUBLISHABLE_KEY)
  : Promise.resolve(null)

const props = defineProps({
  offerId: { type: String, required: true },
})

const route = useRoute()
const router = useRouter()

const articleId = route.query.articleId

const API = '/api'

const buyerEmail = ref('')
const buyerPhoneNumber = ref('')
const buyerAddress = ref('')
const buyerCp = ref('')
const buyerCountry = ref('')
const buyerLoading = ref(false)
const buyerError = ref('')

async function fetchBuyer() {
  if (!buyerId.value) return

  buyerLoading.value = true
  buyerError.value = ''

  try {
    const res = await fetch(`${API}/v1/buyers/${buyerId.value}`, {
      headers: { Authorization: `Bearer ${token.value}` },
    })

    if (!res.ok) {
      buyerError.value = `La API respondio ${res.status} ${res.statusText}`
      return
    }

    const data = await res.json()
    buyerEmail.value = data.email
    buyerPhoneNumber.value = data.phoneNumber
    buyerAddress.value = data.address
    buyerCp.value = data.cp
    buyerCountry.value = data.country
  } catch (e) {
    buyerError.value = 'No se pudo contactar la API'
  } finally {
    buyerLoading.value = false
  }
}

onMounted(async () => {
  await fetchBuyer()
  await handleStripeRedirectResult()
})

const paymentMethods = [
  { value: 'CARD', label: 'Tarjeta de credito/debito' },
  //{ value: 'BANK_TRANSFER', label: 'Transferencia bancaria' },
  { value: 'PAYPAL', label: 'PayPal' },
  { value: 'APPLE_PAY', label: 'Apple Pay' },
  { value: 'GOOGLE_PAY', label: 'Google Pay' },
]

const shippingMethods = [
  { value: 'HOME_DELIVERY', label: 'Envio a domicilio' },
  //{ value: 'PICKUP_POINT', label: 'Recogida en punto de encuentro' },
  //{ value: 'EXPRESS', label: 'Mensajeria urgente' },
]

const paymentMethod = ref('')
const shippingMethod = ref('')

const confirmLoading = ref(false)
const confirmError = ref('')

const clientSecret = ref('')
const paymentAmount = ref(null)
const paymentCurrency = ref('')
// 'succeeded' o 'processing' cuando Stripe acepta el pago. El estado final
// del pago y del articulo lo pone el webhook en el backend
const paymentResult = ref('')
const stripeElements = ref(null)
const paymentElementContainer = ref(null)
const paymentElementReady = ref(false)
const payingWithStripe = ref(false)
const stripePaymentError = ref('')

// Monta el Payment Element de Stripe una vez tenemos el clientSecret del
// PaymentIntent creado por el backend.
async function mountPaymentElement() {
  await nextTick()
  if (!clientSecret.value || !paymentElementContainer.value) return

  const stripe = await stripePromise
  if (!stripe) {
    confirmError.value = 'No se pudo cargar Stripe.js'
    return
  }

  stripeElements.value = stripe.elements({
    clientSecret: clientSecret.value,
    locale: 'es',
    appearance: {
      theme: 'stripe',
      variables: { colorPrimary: '#0f172a', borderRadius: '8px' },
    },
  })
  const paymentElement = stripeElements.value.create('payment')
  paymentElement.on('ready', () => {
    paymentElementReady.value = true
  })
  paymentElement.on('loaderror', (event) => {
    stripePaymentError.value = event.error?.message || 'No se pudo cargar el formulario de pago'
  })
  paymentElement.mount(paymentElementContainer.value)
}

function formatAmount(amount, currency) {
  if (amount == null) return ''
  try {
    return new Intl.NumberFormat('es-ES', { style: 'currency', currency: currency || 'EUR' })
      .format(amount)
  } catch {
    return `${amount} ${currency}`
  }
}

const stripeRedirectError = ref('')

// Si Stripe necesito redirigir fuera de la SPA (3D Secure sin modal, o un
// metodo que lo exige), vuelve aqui con el resultado en la query de
// return_url. El webhook actualiza el pago en el backend, pero no avisa al
// usuario, asi que el front tiene que comprobar el estado al volver.
async function handleStripeRedirectResult() {
  const redirectClientSecret = route.query.payment_intent_client_secret
  if (!redirectClientSecret) return

  const stripe = await stripePromise
  if (!stripe) return

  // Se quitan los parametros de Stripe de la URL para que recargar la
  // pagina no vuelva a procesar el resultado
  router.replace({ query: articleId ? { articleId } : {} })

  const { paymentIntent } = await stripe.retrievePaymentIntent(redirectClientSecret)

  if (paymentIntent?.status === 'succeeded' || paymentIntent?.status === 'processing') {
    paymentResult.value = paymentIntent.status
    return
  }

  // El mismo PaymentIntent se puede volver a confirmar con otro metodo de
  // pago, asi no se crea un pago nuevo en el backend
  stripeRedirectError.value = 'El pago no se pudo completar. Intentalo de nuevo.'
  clientSecret.value = redirectClientSecret
  paymentAmount.value = paymentIntent ? paymentIntent.amount / 100 : null
  paymentCurrency.value = paymentIntent?.currency?.toUpperCase() || ''
  await mountPaymentElement()
}

async function payWithStripe() {
  if (!stripeElements.value) return

  payingWithStripe.value = true
  stripePaymentError.value = ''

  stripeRedirectError.value = ''
  const stripe = await stripePromise

  // redirect: 'if_required' evita salir de la SPA cuando el pago se puede
  // confirmar sin pasos adicionales (p. ej. 3D Secure). El estado final del
  // pago y del articulo los actualiza el webhook de /v1/payments/webhook.
  const { error, paymentIntent } = await stripe.confirmPayment({
    elements: stripeElements.value,
    confirmParams: {
      return_url: window.location.href,
    },
    redirect: 'if_required',
  })

  payingWithStripe.value = false

  // Tarjeta rechazada, datos incompletos... el formulario sigue montado y el
  // comprador puede reintentar con el mismo PaymentIntent
  if (error) {
    stripePaymentError.value = error.message
    return
  }

  paymentResult.value = paymentIntent?.status === 'succeeded' ? 'succeeded' : 'processing'
}

function goHome() {
  router.push({ name: 'home' })
}

// Mapea los valores locales del formulario al enum PaymentMethod del
// backend. PAYPAL no entra aca: sigue su propio flujo con el boton del SDK.
const PAYMENT_METHOD_MAP = {
  CARD: 'CREDIT_CARD',
  TRANSFER: 'BANK_TRANSFER',
  APPLE_PAY: 'APPLE_PAY',
  GOOGLE_PAY: 'GOOGLE_PAY',
}

// La gestion real del envio (etiqueta, recogida, tracking) quedara
// integrada mas adelante con un agregador de transportistas a nivel UE
// (p. ej. Sendcloud o Packlink PRO), en vez de contratar cada transportista
// por separado.
async function confirm() {
  if (!buyerId.value) {
    confirmError.value = 'No se encontro el buyer asociado a tu cuenta.'
    return
  }

  confirmLoading.value = true
  confirmError.value = ''

  const body = {
    buyerId: Number(buyerId.value),
    offerId: Number(props.offerId),
    paymentMethod: PAYMENT_METHOD_MAP[paymentMethod.value],
  }

  try {
    const res = await fetch(`${API}/v1/payments`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token.value}`,
      },
      body: JSON.stringify(body),
    })

    if (!res.ok) {
      const message = await res.text()
      confirmError.value = `La API respondio ${res.status} ${message}`
      return
    }

    const data = await res.json()
    if (!data.clientSecret) {
      confirmError.value = 'El backend no devolvio el clientSecret de Stripe'
      return
    }
    if (!(await stripePromise)) {
      confirmError.value = 'Stripe no esta configurado (falta VITE_STRIPE_PUBLIC_KEY)'
      return
    }
    paymentAmount.value = data.amount
    paymentCurrency.value = data.currency
    clientSecret.value = data.clientSecret
    await mountPaymentElement()
  } catch (e) {
    confirmError.value = 'No se pudo contactar la API'
  } finally {
    confirmLoading.value = false
  }
}

function cancel() {
  router.back()
}

// Carga el SDK oficial de PayPal y renderiza su boton cuando se elige ese
// metodo de pago. El Client ID "sb" es el generico de sandbox de PayPal
// para probar el boton sin credenciales propias; se cambia por el real
// cuando se despliegue a produccion.
const PAYPAL_CLIENT_ID = 'sb'

const paypalContainer = ref(null)
const paypalLoading = ref(false)
const paypalError = ref('')

let paypalScriptPromise = null

function loadPaypalSdk() {
  if (window.paypal) return Promise.resolve()
  if (paypalScriptPromise) return paypalScriptPromise

  paypalScriptPromise = new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `https://www.paypal.com/sdk/js?client-id=${PAYPAL_CLIENT_ID}&currency=EUR`
    script.onload = resolve
    script.onerror = () => reject(new Error('No se pudo cargar el SDK de PayPal'))
    document.head.appendChild(script)
  })

  return paypalScriptPromise
}

// Placeholder: todavia no existe el endpoint que cree la orden de pago en
// el backend. Cuando exista, aqui se debe pedir el orderId al servidor.
async function createPaypalOrder() {
  const res = await fetch(`${API}/v1/payments/paypal/create-order`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token.value}`,
    },
    body: JSON.stringify({ offerId: Number(props.offerId) }),
  })

  if (!res.ok) {
    throw new Error(`La API respondio ${res.status} ${res.statusText}`)
  }

  const data = await res.json()
  return data.orderId
}

// Placeholder: todavia no existe el endpoint que capture el pago aprobado
// en el backend.
async function capturePaypalOrder(orderId) {
  const res = await fetch(`${API}/v1/payments/paypal/capture-order`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token.value}`,
    },
    body: JSON.stringify({
      orderId,
      offerId: Number(props.offerId),
      shippingMethod: shippingMethod.value,
    }),
  })

  if (res.ok) {
    router.push({ name: 'home' })
  }
}

watch(paymentMethod, async (value) => {
  if (value !== 'PAYPAL') return

  paypalError.value = ''
  paypalLoading.value = true

  try {
    await loadPaypalSdk()
    await nextTick()

    if (paypalContainer.value) {
      paypalContainer.value.innerHTML = ''
      window.paypal
        .Buttons({
          createOrder: () => createPaypalOrder(),
          onApprove: (data) => capturePaypalOrder(data.orderID),
        })
        .render(paypalContainer.value)
    }
  } catch (e) {
    paypalError.value = 'No se pudo cargar PayPal'
  } finally {
    paypalLoading.value = false
  }
})
</script>

<template>
  <div class="min-h-screen bg-slate-100">
    <NavBar />

    <main class="p-4">
      <div class="max-w-md mx-auto">
        <header class="mb-6">
          <h1 class="text-2xl font-semibold text-slate-900">Compra</h1>
          <p class="mt-1 text-sm text-slate-500">
            Oferta #{{ offerId }} - elegi como quieres pagar y recibir tu articulo.
          </p>
        </header>

        <div class="mb-4 bg-white rounded-xl shadow-sm border border-slate-200 p-6">
          <h2 class="text-sm font-medium text-slate-700">Tus datos de entrega</h2>

          <p v-if="buyerError" class="mt-2 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ buyerError }}
          </p>

          <dl v-else class="mt-2 space-y-1 text-sm text-slate-600">
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Email</dt>
              <dd>{{ buyerEmail || '-' }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Telefono</dt>
              <dd>{{ buyerPhoneNumber || '-' }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Direccion</dt>
              <dd>{{ buyerAddress || '-' }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Codigo postal</dt>
              <dd>{{ buyerCp || '-' }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-500">Pais</dt>
              <dd>{{ buyerCountry || '-' }}</dd>
            </div>
          </dl>
        </div>

        <div
          v-if="paymentResult"
          class="bg-white rounded-xl shadow-sm border border-slate-200 p-6 text-center"
        >
          <h2 class="text-lg font-semibold text-slate-900">
            {{ paymentResult === 'succeeded' ? 'Pago realizado' : 'Pago en proceso' }}
          </h2>
          <p class="mt-2 text-sm text-slate-500">
            {{
              paymentResult === 'succeeded'
                ? 'Hemos recibido tu pago. El articulo quedara marcado como comprado en unos segundos.'
                : 'Tu banco esta procesando el pago. Te avisaremos cuando se confirme.'
            }}
          </p>
          <button
            type="button"
            class="mt-4 w-full rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                   transition hover:bg-slate-800"
            @click="goHome"
          >
            Volver al inicio
          </button>
        </div>

        <form
          v-else
          class="bg-white rounded-xl shadow-sm border border-slate-200 p-6 space-y-5"
          @submit.prevent="confirm"
        >
          <div>
            <h2 class="text-sm font-medium text-slate-700">Metodo de pago</h2>
            <div class="mt-2 space-y-2">
              <label
                v-for="method in paymentMethods"
                :key="method.value"
                class="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-sm
                       text-slate-700 cursor-pointer transition hover:border-slate-300"
              >
                <input
                  v-model="paymentMethod"
                  type="radio"
                  name="paymentMethod"
                  :value="method.value"
                  :disabled="!!clientSecret"
                  required
                  class="h-4 w-4 border-slate-300 text-slate-900 focus:ring-slate-900"
                />
                {{ method.label }}
              </label>
            </div>
          </div>

          <div>
            <h2 class="text-sm font-medium text-slate-700">Metodo de transporte</h2>
            <div class="mt-2 space-y-2">
              <label
                v-for="method in shippingMethods"
                :key="method.value"
                class="flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-sm
                       text-slate-700 cursor-pointer transition hover:border-slate-300"
              >
                <input
                  v-model="shippingMethod"
                  type="radio"
                  name="shippingMethod"
                  :value="method.value"
                  :disabled="!!clientSecret"
                  required
                  class="h-4 w-4 border-slate-300 text-slate-900 focus:ring-slate-900"
                />
                {{ method.label }}
              </label>
            </div>
            <p class="mt-2 text-xs text-slate-400">
              La generacion de etiquetas y el seguimiento del envio se gestionaran mas
              adelante a traves de un agregador de transportistas a nivel UE.
            </p>
          </div>

          <div v-if="paymentMethod === 'PAYPAL'">
            <p v-if="paypalLoading" class="text-sm text-slate-500">Cargando PayPal...</p>
            <p v-if="paypalError" class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
              {{ paypalError }}
            </p>
            <div ref="paypalContainer"></div>
          </div>

          <div v-else-if="clientSecret">
            <p
              v-if="stripeRedirectError"
              class="mb-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700"
            >
              {{ stripeRedirectError }}
            </p>

            <div
              v-if="paymentAmount != null"
              class="mb-4 flex justify-between text-sm font-medium text-slate-700"
            >
              <span>Total</span>
              <span>{{ formatAmount(paymentAmount, paymentCurrency) }}</span>
            </div>

            <div ref="paymentElementContainer"></div>
            <p v-if="!paymentElementReady && !stripePaymentError" class="text-sm text-slate-500">
              Cargando formulario de pago...
            </p>

            <p
              v-if="stripePaymentError"
              class="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700"
            >
              {{ stripePaymentError }}
            </p>

            <button
              type="button"
              :disabled="payingWithStripe || !paymentElementReady"
              class="mt-4 w-full rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                     transition hover:bg-slate-800 disabled:opacity-50"
              @click="payWithStripe"
            >
              {{
                payingWithStripe
                  ? 'Pagando...'
                  : `Pagar ${formatAmount(paymentAmount, paymentCurrency)}`.trim()
              }}
            </button>
          </div>

          <div class="flex gap-2">
            <button
              v-if="paymentMethod !== 'PAYPAL' && !clientSecret"
              type="submit"
              :disabled="confirmLoading"
              class="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                     transition hover:bg-slate-800 disabled:opacity-50"
            >
              {{ confirmLoading ? 'Confirmando...' : 'Confirmar compra' }}
            </button>
            <button
              type="button"
              :disabled="payingWithStripe"
              class="flex-1 rounded-lg bg-white px-3 py-2 text-sm font-medium text-slate-600
                     border border-slate-200 transition hover:bg-slate-50 disabled:opacity-50"
              @click="cancel"
            >
              Cancelar
            </button>
          </div>

          <p v-if="confirmError" class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ confirmError }}
          </p>
        </form>
      </div>
    </main>
  </div>
</template>
