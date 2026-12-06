<script setup>
import { ref } from 'vue'
import NavBar from '../components/NavBar.vue'
import {
  name as savedName,
  email as savedEmail,
  phoneNumber as savedPhoneNumber,
  country as savedCountry,
  cp as savedCp,
  address as savedAddress,
  iban as savedIban,
  paypal as savedPaypal,
  role,
  token,
  setName,
  setEmail,
  setPhoneNumber,
  setCountry,
  setCp,
  setAddress,
  setIban,
  setPaypal,
} from '../auth'

const API = '/api'

const EUROPEAN_COUNTRIES = [
  'Alemania',
  'Austria',
  'Belgica',
  'Bulgaria',
  'Chipre',
  'Croacia',
  'Dinamarca',
  'Eslovaquia',
  'Eslovenia',
  'Espana',
  'Estonia',
  'Finlandia',
  'Francia',
  'Grecia',
  'Hungria',
  'Irlanda',
  'Islandia',
  'Italia',
  'Letonia',
  'Liechtenstein',
  'Lituania',
  'Luxemburgo',
  'Malta',
  'Noruega',
  'Paises Bajos',
  'Polonia',
  'Portugal',
  'Reino Unido',
  'Republica Checa',
  'Rumania',
  'Suecia',
  'Suiza',
]

const name = ref(savedName.value ?? '')
const email = ref(savedEmail.value ?? '')
const phoneNumber = ref(savedPhoneNumber.value ?? '')
const country = ref(savedCountry.value ?? '')
const cp = ref(savedCp.value ?? '')
const address = ref(savedAddress.value ?? '')
const iban = ref(savedIban.value ?? '')
const paypal = ref(savedPaypal.value ?? '')
const saved = ref(false)
const error = ref('')
const loading = ref(false)

// Si ya habia algun dato guardado (completo o parcial) antes de abrir el
// formulario, el buyer/seller ya existe en el backend y hay que actualizarlo
// (PUT) en vez de crearlo (POST). Se actualiza a true tras el primer POST
// exitoso para que un segundo guardado en la misma visita ya use PUT.
const hasExistingData = ref(!!(savedName.value || savedEmail.value || savedPhoneNumber.value))

// role no se edita en este formulario: viene del login/registro y solo se usa
// para elegir el endpoint. El backend identifica al usuario a partir del token.
async function submit() {
  loading.value = true
  error.value = ''
  saved.value = false

  const path = role.value === 'BUYER' ? '/v1/buyers' : role.value === 'SELLER' ? '/v1/sellers' : null

  if (!path) {
    error.value = `No hay un endpoint de perfil para el rol ${role.value}`
    loading.value = false
    return
  }

  const body =
    role.value === 'BUYER'
      ? {
          name: name.value,
          email: email.value,
          phoneNumber: phoneNumber.value,
          country: country.value,
          cp: cp.value,
          address: address.value,
        }
      : {
          name: name.value,
          email: email.value,
          phoneNumber: phoneNumber.value,
          IBAN: iban.value,
          PayPal: paypal.value,
        }

  try {
    const res = await fetch(API + path, {
      method: hasExistingData.value ? 'PUT' : 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token.value}`,
      },
      body: JSON.stringify(body),
    })

    if (!res.ok) {
      const message = await res.text()
      error.value = `${message}`
      return
    }

    setName(name.value)
    setEmail(email.value)
    setPhoneNumber(phoneNumber.value)

    if (role.value === 'BUYER') {
      setCountry(country.value)
      setCp(cp.value)
      setAddress(address.value)
    } else {
      setIban(iban.value)
      setPaypal(paypal.value)
    }

    saved.value = true
    hasExistingData.value = true
  } catch (e) {
    error.value = 'No se pudo contactar la API'
  } finally {
    loading.value = false
  }
}

function clear() {
  name.value = ''
  email.value = ''
  phoneNumber.value = ''
  country.value = ''
  cp.value = ''
  address.value = ''
  iban.value = ''
  paypal.value = ''
  saved.value = false
  error.value = ''
}
</script>

<template>
  <div class="min-h-screen bg-slate-100">
    <NavBar />

    <main class="p-4">
      <div class="max-w-md mx-auto">
        <header class="mb-6">
          <h1 class="text-2xl font-semibold text-slate-900">Mi perfil</h1>
          <p class="mt-1 text-sm text-slate-500">Completa tus datos de contacto.</p>
        </header>

        <form
          class="bg-white rounded-xl shadow-sm border border-slate-200 p-6 space-y-4"
          @submit.prevent="submit"
        >
          <div>
            <label class="block text-sm font-medium text-slate-700">Nombre</label>
            <input
              v-model="name"
              type="text"
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
            />
          </div>

          <div>
            <label class="block text-sm font-medium text-slate-700">Email</label>
            <input
              v-model="email"
              type="email"
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
            />
          </div>

          <div>
            <label class="block text-sm font-medium text-slate-700">Numero de telefono</label>
            <input
              v-model="phoneNumber"
              type="tel"
              class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                     focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
            />
          </div>

          <template v-if="role === 'BUYER'">
            <div>
              <label class="block text-sm font-medium text-slate-700">Pais</label>
              <select
                v-model="country"
                class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                       focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
              >
                <option value="" disabled>Selecciona un pais</option>
                <option v-for="option in EUROPEAN_COUNTRIES" :key="option" :value="option">
                  {{ option }}
                </option>
              </select>
            </div>

            <div>
              <label class="block text-sm font-medium text-slate-700">Direccion</label>
              <input
                v-model="address"
                type="text"
                class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                       focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
              />
            </div>

            <div>
              <label class="block text-sm font-medium text-slate-700">Codigo postal</label>
              <input
                v-model="cp"
                type="text"
                class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                       focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
              />
            </div>
          </template>

          <template v-else-if="role === 'SELLER'">
            <div>
              <label class="block text-sm font-medium text-slate-700">IBAN</label>
              <input
                v-model="iban"
                type="text"
                class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                       focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
              />
            </div>

            <div>
              <label class="block text-sm font-medium text-slate-700">Paypal</label>
              <input
                v-model="paypal"
                type="text"
                class="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm
                       focus:border-slate-900 focus:outline-none focus:ring-1 focus:ring-slate-900"
              />
            </div>
          </template>

          <div class="flex gap-2">
            <button
              type="submit"
              :disabled="loading"
              class="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white
                     transition hover:bg-slate-800 disabled:opacity-50"
            >
              {{ loading ? 'Guardando...' : 'Guardar' }}
            </button>
            <button
              type="button"
              class="flex-1 rounded-lg bg-white px-3 py-2 text-sm font-medium text-slate-600
                     border border-slate-200 transition hover:bg-slate-50"
              @click="clear"
            >
              Limpiar
            </button>
          </div>

          <p v-if="saved" class="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">
            Perfil guardado correctamente.
          </p>

          <p v-if="error" class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
            {{ error }}
          </p>
        </form>
      </div>
    </main>
  </div>
</template>
