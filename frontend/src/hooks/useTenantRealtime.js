import { useEffect, useRef } from 'react'
import { Client } from '@stomp/stompjs'
import SockJS from 'sockjs-client'
import { useAuth } from '../context/AuthContext'

/**
 * Subscribes to tenant-scoped STOMP topics and invokes callbacks on push events.
 * Auth uses JWT query param; subscription is restricted to the caller's tenant on the server.
 * SUPER_ADMIN can subscribe to /topic/platform.activity for the live audit feed.
 */
export function useTenantRealtime({ onStudentEvent, onCourseEvent, onActivityEvent } = {}) {
  const { user, accessToken } = useAuth()
  const studentCb = useRef(onStudentEvent)
  const courseCb = useRef(onCourseEvent)
  const activityCb = useRef(onActivityEvent)
  studentCb.current = onStudentEvent
  courseCb.current = onCourseEvent
  activityCb.current = onActivityEvent

  useEffect(() => {
    if (!user?.tenantId || !accessToken) {
      return undefined
    }

    const isSuper = user.role === 'SUPER_ADMIN' || user.tenantId === 'PLATFORM'
    // Super admin skips student/course topics (uses tenant picker instead) but may use platform activity.
    if (isSuper && !activityCb.current) {
      return undefined
    }

    const client = new Client({
      webSocketFactory: () => new SockJS(`/ws?access_token=${encodeURIComponent(accessToken)}`),
      reconnectDelay: 4000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        if (!isSuper) {
          const tenant = user.tenantId
          client.subscribe(`/topic/tenant.${tenant}.students`, (message) => {
            try {
              const payload = JSON.parse(message.body)
              studentCb.current?.(payload)
            } catch {
              // ignore malformed payloads
            }
          })
          client.subscribe(`/topic/tenant.${tenant}.courses`, (message) => {
            try {
              const payload = JSON.parse(message.body)
              courseCb.current?.(payload)
            } catch {
              // ignore malformed payloads
            }
          })
          if (activityCb.current) {
            client.subscribe(`/topic/tenant.${tenant}.activity`, (message) => {
              try {
                const payload = JSON.parse(message.body)
                activityCb.current?.(payload)
              } catch {
                // ignore malformed payloads
              }
            })
          }
        } else if (activityCb.current) {
          client.subscribe('/topic/platform.activity', (message) => {
            try {
              const payload = JSON.parse(message.body)
              activityCb.current?.(payload)
            } catch {
              // ignore malformed payloads
            }
          })
        }
      },
      onStompError: (frame) => {
        console.warn('STOMP error', frame.headers['message'] || frame.body)
      },
      onWebSocketError: () => {
        console.warn('WebSocket connection error')
      }
    })

    client.activate()
    return () => {
      client.deactivate()
    }
  }, [user?.tenantId, user?.role, accessToken])
}
