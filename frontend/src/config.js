export const CONFIG = {
  cognitoDomain: "https://dsy1107-grupo8-app.auth.us-east-1.amazoncognito.com",
  clientId: "ccl9h8icl69iti2b4krufbcc5",
  redirectUri: "http://localhost:5173/",
  // En desarrollo se usa el backend local (puerto 8080), que es el que tiene el
  // flujo Kafka/Rabbit completo que se demuestra en EP5. Al compilar para la
  // nube, VITE_API_URL permite apuntar al API Gateway de AWS.
  //   PowerShell: $env:VITE_API_URL="https://vgit7wwug4.execute-api.us-east-1.amazonaws.com"; npm run dev
  apiGatewayUrl:
    import.meta.env.VITE_API_URL ||
    (import.meta.env.DEV
      ? "http://localhost:8080"
      : "https://vgit7wwug4.execute-api.us-east-1.amazonaws.com"),
  // Servicios de streaming levantados en local (EP5).
  analiticaUrl: "http://localhost:8084",
  adminKafkaUrl: "http://localhost:8082"
};
