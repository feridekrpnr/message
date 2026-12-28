import { Fragment, useCallback, useEffect, useLayoutEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Client } from "@stomp/stompjs";
import { api } from "./api.js";
import { getInitialLanguage, translations } from "./i18n.js";

const iconPaths = {
  search: <><circle cx="11" cy="11" r="7" /><path d="m20 20-4-4" /></>,
  plus: <><path d="M12 5v14" /><path d="M5 12h14" /></>,
  logout: <><path d="M10 17l5-5-5-5" /><path d="M15 12H3" /><path d="M12 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-6" /></>,
  image: <><rect x="3" y="3" width="18" height="18" rx="3" /><circle cx="8.5" cy="8.5" r="1.5" /><path d="m21 15-5-5L5 21" /></>,
  attachment: <><path d="m21.4 11.1-8.5 8.5a5.5 5.5 0 0 1-7.8-7.8l9.2-9.2a3.7 3.7 0 0 1 5.2 5.2l-9.2 9.2a1.8 1.8 0 0 1-2.6-2.6l8.5-8.5" /></>,
  file: <><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" /><path d="M14 2v6h6M8 13h8M8 17h8" /></>,
  send: <><path d="m22 2-7 20-4-9-9-4Z" /><path d="M22 2 11 13" /></>,
  back: <><path d="m15 18-6-6 6-6" /><path d="M9 12h12" /></>,
};

function Icon({ name, size = 18 }) {
  return (
    <svg
      aria-hidden="true"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      {iconPaths[name]}
    </svg>
  );
}

function Avatar({ name, online = false, tone = "violet", large = false }) {
  return (
    <span className={`avatar-wrap ${large ? "avatar-large" : ""}`}>
      <span className={`avatar avatar-${tone}`}>
        {name?.avatarUrl
          ? <img src={name.avatarUrl} alt="" />
          : (typeof name === "string" ? name[0]?.toUpperCase() : name?.displayName?.[0]?.toUpperCase() || name?.username?.[0]?.toUpperCase())}
      </span>
      <span className={`presence-dot ${online ? "online" : ""}`} />
    </span>
  );
}

function dateLabel(value, language, labels) {
  const date = new Date(value);
  const today = new Date();
  const yesterday = new Date();
  yesterday.setDate(today.getDate() - 1);
  const sameDay = (first, second) =>
    first.getFullYear() === second.getFullYear()
    && first.getMonth() === second.getMonth()
    && first.getDate() === second.getDate();

  if (sameDay(date, today)) return labels.today;
  if (sameDay(date, yesterday)) return labels.yesterday;
  return date.toLocaleDateString(language === "tr" ? "tr-TR" : "en-US", {
    day: "numeric",
    month: "long",
    year: "numeric",
  });
}

function companyAddressHref(address) {
  if (!address) return null;
  try {
    const url = new URL(address);
    return ["http:", "https:"].includes(url.protocol) ? url.href : null;
  } catch {
    return null;
  }
}

export default function App() {
  const [language, setLanguage] = useState(getInitialLanguage);
  const t = translations[language];
  const [user, setUser] = useState(null);
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [companyName, setCompanyName] = useState("");
  const [companyAddress, setCompanyAddress] = useState("");
  const [email, setEmail] = useState("");
  const [verificationCode, setVerificationCode] = useState("");
  const [verificationRequired, setVerificationRequired] = useState(false);
  const [companyLogo, setCompanyLogo] = useState(null);
  const [companyLogoPreview, setCompanyLogoPreview] = useState("");
  const [registering, setRegistering] = useState(false);
  const [users, setUsers] = useState([]);
  const [chats, setChats] = useState([]);
  const [activeChat, setActiveChat] = useState(null);
  const [messages, setMessages] = useState([]);
  const [hasOlderMessages, setHasOlderMessages] = useState(false);
  const [loadingOlderMessages, setLoadingOlderMessages] = useState(false);
  const [initialHistoryLoaded, setInitialHistoryLoaded] = useState(false);
  const [draft, setDraft] = useState("");
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const [profileEditorOpen, setProfileEditorOpen] = useState(false);
  const [profileName, setProfileName] = useState("");
  const [profileAvatar, setProfileAvatar] = useState(null);
  const [profilePreview, setProfilePreview] = useState("");
  const [savingProfile, setSavingProfile] = useState(false);
  const [groupDialogOpen, setGroupDialogOpen] = useState(false);
  const [groupName, setGroupName] = useState("");
  const [groupVisibility, setGroupVisibility] = useState("PRIVATE");
  const [groupMembers, setGroupMembers] = useState([]);
  const [creatingGroup, setCreatingGroup] = useState(false);
  const [conversationInfoOpen, setConversationInfoOpen] = useState(false);
  const [promotingUsername, setPromotingUsername] = useState("");
  const [infoError, setInfoError] = useState("");
  const [personInfo, setPersonInfo] = useState(null);
  const [personInfoGroup, setPersonInfoGroup] = useState(null);
  const [openActionMenu, setOpenActionMenu] = useState(null);
  const [uploadingGroupAvatar, setUploadingGroupAvatar] = useState(false);
  const clientRef = useRef(null);
  const activeChatRef = useRef(activeChat);
  const imageInputRef = useRef(null);
  const composerInputRef = useRef(null);
  const messageListRef = useRef(null);
  const pendingScrollRestoreRef = useRef(null);
  const initialScrollChatRef = useRef(null);
  const stickToBottomRef = useRef(true);
  const loadingOlderChatRef = useRef(null);
  const profileInputRef = useRef(null);
  const groupAvatarInputRef = useRef(null);
  const profileMenuRef = useRef(null);
  activeChatRef.current = activeChat;

  useEffect(() => {
    localStorage.setItem("mimo-language", language);
    document.documentElement.lang = language;
  }, [language]);

  function showPersonInfo(person, group = null) {
    setOpenActionMenu(null);
    setPersonInfo(person);
    setPersonInfoGroup(group);
    setInfoError("");
  }

  const refreshLists = useCallback(async () => {
    const [availableUsers, userChats] = await Promise.all([
      api.get("/api/users"),
      api.get("/api/chats"),
    ]);
    setUsers(availableUsers);
    setChats(userChats);
  }, []);

  const markChatRead = useCallback(async (chatId) => {
    if (document.visibilityState !== "visible") return;
    try {
      const receipt = await api.markChatRead(chatId);
      setChats((current) => current.map((chat) => chat.id === chatId
        ? {
          ...chat,
          unreadCount: 0,
          currentUserReadThrough: receipt.lastReadMessageId,
        }
        : chat));
    } catch (exception) {
      setError(exception.message);
    }
  }, []);

  useEffect(() => {
    api.get("/api/auth/me")
      .then(setUser)
      .catch((exception) => {
        setUser(null);
        if (exception.message !== "Oturumun sona ermiş. Devam etmek için yeniden giriş yap.") {
          setError(exception.message);
        }
      });
  }, []);

  useEffect(() => {
    if (!profileMenuOpen) return undefined;
    function closeOnOutsideClick(event) {
      if (!profileMenuRef.current?.contains(event.target)) setProfileMenuOpen(false);
    }
    function closeOnEscape(event) {
      if (event.key === "Escape") setProfileMenuOpen(false);
    }
    document.addEventListener("mousedown", closeOnOutsideClick);
    document.addEventListener("keydown", closeOnEscape);
    return () => {
      document.removeEventListener("mousedown", closeOnOutsideClick);
      document.removeEventListener("keydown", closeOnEscape);
    };
  }, [profileMenuOpen]);

  useEffect(() => {
    if (!profileAvatar) {
      setProfilePreview(user?.avatarUrl ?? "");
      return undefined;
    }
    const previewUrl = URL.createObjectURL(profileAvatar);
    setProfilePreview(previewUrl);
    return () => URL.revokeObjectURL(previewUrl);
  }, [profileAvatar, user?.avatarUrl]);

  useEffect(() => {
    if (!user) return;
    refreshLists().catch((exception) => setError(exception.message));

    const configuredWsUrl = import.meta.env.VITE_WS_URL;
    const defaultWsUrl = `${location.protocol === "https:" ? "wss" : "ws"}://${location.host}/ws`;
    const client = new Client({
      brokerURL: configuredWsUrl || defaultWsUrl,
      reconnectDelay: 3000,
      onConnect: () => {
        setError("");
        client.subscribe("/topic/presence", (frame) => {
          const update = JSON.parse(frame.body);
          setUsers((current) => current.map((person) =>
            person.username === update.username ? { ...person, online: update.online } : person,
          ));
          const updatePresence = (chat) => ({
            ...chat,
            online: chat.otherUsername === update.username ? update.online : chat.online,
            participants: chat.participants?.map((participant) =>
              participant.username === update.username
                ? { ...participant, online: update.online }
                : participant),
          });
          setChats((current) => current.map(updatePresence));
          setActiveChat((current) => current ? updatePresence(current) : current);
        });
        client.subscribe("/topic/profiles", (frame) => {
          const profile = JSON.parse(frame.body);
          setUsers((current) => current.map((person) =>
            person.username === profile.username
              ? { ...person, displayName: profile.displayName, avatarUrl: profile.avatarUrl }
              : person,
          ));
          const updateProfile = (chat) => ({
            ...chat,
            ...(chat.otherUsername === profile.username
              ? { displayName: profile.displayName, avatarUrl: profile.avatarUrl }
              : {}),
            participants: chat.participants?.map((participant) =>
              participant.username === profile.username
                ? { ...participant, displayName: profile.displayName, avatarUrl: profile.avatarUrl }
                : participant),
          });
          setChats((current) => current.map(updateProfile));
          setActiveChat((current) => current ? updateProfile(current) : current);
        });
        client.subscribe("/topic/chat-profiles", (frame) => {
          const updatedChat = JSON.parse(frame.body);
          setChats((current) => current.map((chat) => chat.id === updatedChat.id ? updatedChat : chat));
          setActiveChat((current) => current?.id === updatedChat.id ? updatedChat : current);
        });
        client.subscribe("/user/queue/chat-read", (frame) => {
          const receipt = JSON.parse(frame.body);
          setChats((current) => current.map((chat) => {
            if (chat.id !== receipt.chatId) return chat;
            if (receipt.username === user.username) {
              return {
                ...chat,
                unreadCount: 0,
                currentUserReadThrough: receipt.lastReadMessageId,
              };
            }
            if (!chat.groupChat && chat.otherUsername === receipt.username) {
              return { ...chat, peerReadThrough: receipt.lastReadMessageId };
            }
            return chat;
          }));
          if (receipt.username === activeChatRef.current?.otherUsername) {
            setMessages((current) => current.map((message) => (
              message.sender === user.username
                && message.id <= receipt.lastReadMessageId
                ? { ...message, readByRecipient: true }
                : message
            )));
          }
        });
        refreshLists().catch((exception) => setError(exception.message));
        client.subscribe("/user/queue/messages", (frame) => {
          const incoming = JSON.parse(frame.body);
          if (incoming.chatId === activeChatRef.current?.id) {
            appendLiveMessage(incoming);
            markChatRead(incoming.chatId);
          }
          refreshLists().catch((exception) => setError(exception.message));
        });
        if (activeChatRef.current) {
          markChatRead(activeChatRef.current.id);
        }
      },
      onStompError: () => setError("Mesaj bağlantısı kurulamadı."),
      onWebSocketError: () => setError("Mesaj sunucusuna bağlanılamadı."),
    });
    client.activate();
    clientRef.current = client;
    return () => {
      client.deactivate();
      clientRef.current = null;
    };
  }, [user, refreshLists, markChatRead]);

  useEffect(() => {
    if (!activeChat) {
      setMessages([]);
      setInitialHistoryLoaded(false);
      setHasOlderMessages(false);
      return;
    }
    const chatId = activeChat.id;
    let cancelled = false;
    initialScrollChatRef.current = chatId;
    pendingScrollRestoreRef.current = null;
    loadingOlderChatRef.current = null;
    setMessages([]);
    setInitialHistoryLoaded(false);
    setHasOlderMessages(false);
    setLoadingOlderMessages(false);
    api.getMessages(chatId)
      .then((page) => {
        if (cancelled || activeChatRef.current?.id !== chatId) return;
        setMessages(page.messages);
        setHasOlderMessages(page.hasMore);
        setInitialHistoryLoaded(true);
      })
      .catch((exception) => {
        if (!cancelled) setError(exception.message);
      });
    return () => { cancelled = true; };
  }, [activeChat?.id]);

  useEffect(() => {
    if (!activeChat || !initialHistoryLoaded || document.visibilityState !== "visible") return;
    markChatRead(activeChat.id);
  }, [activeChat?.id, initialHistoryLoaded, markChatRead]);

  useEffect(() => {
    function markActiveChatReadWhenVisible() {
      if (document.visibilityState === "visible" && activeChatRef.current) {
        markChatRead(activeChatRef.current.id);
      }
    }
    document.addEventListener("visibilitychange", markActiveChatReadWhenVisible);
    return () => document.removeEventListener("visibilitychange", markActiveChatReadWhenVisible);
  }, [markChatRead]);

  useEffect(() => {
    if (!activeChat) return;
    composerInputRef.current?.focus();
  }, [activeChat?.id]);

  useLayoutEffect(() => {
    const messageList = messageListRef.current;
    if (!activeChat || !messageList || !initialHistoryLoaded) return undefined;

    if (pendingScrollRestoreRef.current?.chatId === activeChat.id) {
      const { scrollHeight, scrollTop } = pendingScrollRestoreRef.current;
      pendingScrollRestoreRef.current = null;
      messageList.scrollTop = scrollTop + messageList.scrollHeight - scrollHeight;
    } else if (initialScrollChatRef.current === activeChat.id) {
      initialScrollChatRef.current = null;
      messageList.scrollTop = messageList.scrollHeight;
    } else if (stickToBottomRef.current) {
      stickToBottomRef.current = false;
      messageList.scrollTop = messageList.scrollHeight;
    }

    return undefined;
  }, [messages, activeChat?.id, initialHistoryLoaded]);

  async function loadOlderMessages() {
    if (!activeChat
      || !hasOlderMessages
      || loadingOlderChatRef.current === activeChat.id
      || messages.length === 0) return;
    const chatId = activeChat.id;
    const beforeId = messages[0].id;
    loadingOlderChatRef.current = chatId;
    setLoadingOlderMessages(true);
    try {
      const page = await api.getMessages(chatId, beforeId);
      if (activeChatRef.current?.id !== chatId) return;
      const list = messageListRef.current;
      pendingScrollRestoreRef.current = list
        ? { chatId, scrollHeight: list.scrollHeight, scrollTop: list.scrollTop }
        : null;
      setMessages((current) => {
        const knownIds = new Set(current.map((message) => message.id));
        const older = page.messages.filter((message) => !knownIds.has(message.id));
        return [...older, ...current];
      });
      setHasOlderMessages(page.hasMore);
    } catch (exception) {
      setError(exception.message);
    } finally {
      if (loadingOlderChatRef.current === chatId) {
        loadingOlderChatRef.current = null;
        if (activeChatRef.current?.id === chatId) setLoadingOlderMessages(false);
      }
    }
  }

  function handleMessageListScroll(event) {
    const list = event.currentTarget;
    if (list.scrollHeight - list.scrollTop - list.clientHeight < 80) {
      stickToBottomRef.current = true;
    } else {
      stickToBottomRef.current = false;
    }
    if (list.scrollTop < 70) loadOlderMessages();
  }

  function appendLiveMessage(message) {
    const list = messageListRef.current;
    if (list) {
      stickToBottomRef.current = list.scrollHeight - list.scrollTop - list.clientHeight < 100;
    }
    setMessages((current) => current.some((item) => item.id === message.id)
      ? current
      : [...current, message]);
  }

  useEffect(() => {
    if (!companyLogo) {
      setCompanyLogoPreview("");
      return undefined;
    }
    const previewUrl = URL.createObjectURL(companyLogo);
    setCompanyLogoPreview(previewUrl);
    return () => URL.revokeObjectURL(previewUrl);
  }, [companyLogo]);

  async function authenticate(event) {
    event.preventDefault();
    setError("");
    try {
      let signedIn;
      if (!registering) {
        signedIn = await api.post("/api/auth/login", { username, password });
      } else if (!verificationRequired) {
        const start = await api.registerStart({
          username, password, email, companyName, companyAddress, companyLogo,
        });
        setVerificationRequired(start.verificationRequired);
        setError("");
        setVerificationCode("");
        return;
      } else {
        signedIn = await api.registerVerify(email, verificationCode);
      }
      setUser(signedIn);
      setPassword("");
      setCompanyName("");
      setCompanyAddress("");
      setEmail("");
      setVerificationCode("");
      setVerificationRequired(false);
      setCompanyLogo(null);
    } catch (exception) {
      setError(exception.message);
    }
  }

  async function openChat(otherUsername) {
    setError("");
    try {
      const chat = await api.post("/api/chats", { username: otherUsername });
      setActiveChat(chat);
      await refreshLists();
    } catch (exception) {
      setError(exception.message);
    }
  }

  async function openListedChat(chat) {
    const isMember = chat.participants?.some((participant) => participant.username === user.username);
    if (chat.groupChat && chat.groupVisibility === "GLOBAL" && !isMember) {
      try {
        const joined = await api.post(`/api/chats/${chat.id}/join`, {});
        setActiveChat(joined);
        await refreshLists();
      } catch (exception) {
        setError(exception.message);
      }
      return;
    }
    setActiveChat(chat);
  }

  async function createGroupChat(event) {
    event.preventDefault();
    setError("");
    setCreatingGroup(true);
    try {
      const chat = await api.post("/api/chats/group", {
        name: groupName.trim(),
        usernames: groupMembers,
        visibility: groupVisibility,
      });
      setActiveChat(chat);
      setGroupDialogOpen(false);
      setGroupName("");
      setGroupVisibility("PRIVATE");
      setGroupMembers([]);
      await refreshLists();
    } catch (exception) {
      setError(exception.message);
    } finally {
      setCreatingGroup(false);
    }
  }

  async function promoteGroupAdmin(username) {
    if (!activeChat?.groupChat) return;
    setInfoError("");
    setPromotingUsername(username);
    try {
      const updatedChat = await api.post(`/api/chats/${activeChat.id}/admins`, { username });
      setActiveChat(updatedChat);
      setChats((current) => current.map((chat) => chat.id === updatedChat.id ? updatedChat : chat));
      setPersonInfo((current) => current?.username === username
        ? { ...current, admin: true }
        : current);
    } catch (exception) {
      setInfoError(exception.message);
    } finally {
      setPromotingUsername("");
    }
  }

  async function claimGroupAdmin() {
    if (!activeChat?.groupChat) return;
    setInfoError("");
    setPromotingUsername(user.username);
    try {
      const updatedChat = await api.post(`/api/chats/${activeChat.id}/admins/claim`);
      setActiveChat(updatedChat);
      setChats((current) => current.map((chat) => chat.id === updatedChat.id ? updatedChat : chat));
    } catch (exception) {
      setInfoError(exception.message);
    } finally {
      setPromotingUsername("");
    }
  }

  async function changeGroupAvatar(event) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file || !activeChat?.groupChat || !activeChat.currentUserAdmin) return;
    setInfoError("");
    setUploadingGroupAvatar(true);
    try {
      const updatedChat = await api.uploadFile(`/api/chats/${activeChat.id}/avatar`, file);
      setActiveChat(updatedChat);
      setChats((current) => current.map((chat) => chat.id === updatedChat.id ? updatedChat : chat));
    } catch (exception) {
      setInfoError(exception.message);
    } finally {
      setUploadingGroupAvatar(false);
    }
  }

  async function sendMessage(event) {
    event.preventDefault();
    const content = draft.trim();
    if (!content || !activeChat || !clientRef.current?.connected) return;
    clientRef.current.publish({
      destination: "/app/messages",
      body: JSON.stringify({ chatId: activeChat.id, content }),
    });
    setDraft("");
  }

  async function shareFile(event) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file || !activeChat) return;
    setError("");
    setUploading(true);
    try {
      const sent = await api.upload(
        `/api/chats/${activeChat.id}/media`,
        file,
        draft.trim(),
      );
      appendLiveMessage(sent);
      setDraft("");
    } catch (exception) {
      setError(exception.message);
    } finally {
      setUploading(false);
    }
  }

  async function logout() {
    try {
      await api.post("/api/auth/logout");
    } finally {
      setUser(null);
      setActiveChat(null);
      setChats([]);
      setUsers([]);
    }
  }

  function openProfileEditor() {
    setProfileName(user.displayName || user.username);
    setProfileAvatar(null);
    setProfileMenuOpen(false);
    setError("");
    setProfileEditorOpen(true);
  }

  async function saveProfile(event) {
    event.preventDefault();
    setSavingProfile(true);
    setError("");
    try {
      const updatedProfile = await api.updateProfile(profileName.trim(), profileAvatar);
      setUser(updatedProfile);
      setProfileAvatar(null);
      setProfileEditorOpen(false);
      await refreshLists();
    } catch (exception) {
      setError(exception.message);
    } finally {
      setSavingProfile(false);
    }
  }

  if (!user) {
    return (
      <main className="auth-page">
        <section className="auth-showcase">
          <div className="showcase-brand"><span className="brand-mark">m</span><span>mimo</span></div>
          <div className="showcase-copy">
            <span className="showcase-kicker">DAHA YAKIN, DAHA KOLAY</span>
            <h1>Güzel sohbetler<br />küçük bir merhaba<br />ile başlar.</h1>
            <p>Sevdiklerinle arandaki mesafeyi birkaç mesajla kapat.</p>
            <div className="showcase-chat">
              <span className="showcase-avatar">A</span>
              <span><b>Ayşe</b><small>Bir kahveye ne dersin? ☕</small></span>
              <span className="showcase-time">şimdi</span>
            </div>
            <div className="showcase-orbit orbit-one" />
            <div className="showcase-orbit orbit-two" />
          </div>
          <span className="showcase-foot">Sade, güvenli ve sana ait.</span>
        </section>
        <section className="auth-panel">
          <form className="auth-card" onSubmit={authenticate}>
            <div className="auth-card-top">
              <p className="auth-overline">{registering ? t.newAccount : t.welcome}</p>
              <div className="language-switch" aria-label="Language">
                <button type="button" className={language === "tr" ? "active" : ""} onClick={() => setLanguage("tr")}>TR</button>
                <button type="button" className={language === "en" ? "active" : ""} onClick={() => setLanguage("en")}>EN</button>
              </div>
            </div>
            <h2>{registering ? t.joinTitle : t.helloTitle}</h2>
            <p className="auth-intro">{registering ? t.joinIntro : t.loginIntro}</p>
            {registering && (
              <>
                {verificationRequired && (
                  <div className="verification-panel">
                    <strong>{t.verificationTitle}</strong>
                    <p>{t.verificationIntro} {email}.</p>
                    <label>
                      {t.verificationCode}
                      <input
                        autoComplete="one-time-code"
                        inputMode="numeric"
                        minLength={6}
                        maxLength={6}
                        pattern="[0-9]{6}"
                        required
                        value={verificationCode}
                        onChange={(event) => setVerificationCode(event.target.value.replace(/\D/g, ""))}
                        placeholder="111111"
                      />
                    </label>
                  </div>
                )}
                <label>
                  {t.companyName} <span className="required-mark">{t.required}</span>
                  <input
                    maxLength={120}
                    required
                    value={companyName}
                    onChange={(event) => setCompanyName(event.target.value)}
                    placeholder={t.companyNamePlaceholder}
                  />
                </label>
                <label>
                  {t.companyAddress} <small>({t.optional})</small>
                  <input
                    maxLength={255}
                    value={companyAddress}
                    onChange={(event) => setCompanyAddress(event.target.value)}
                    placeholder={t.companyAddressPlaceholder}
                  />
                </label>
                <label className="company-logo-field">
                  {t.companyLogo} <small>({t.optional})</small>
                  <input
                    className="hidden-input"
                    type="file"
                    accept="image/png,image/jpeg"
                    onChange={(event) => {
                      setCompanyLogo(event.target.files?.[0] ?? null);
                      event.target.value = "";
                    }}
                  />
                  <span className="company-logo-picker">
                    {companyLogoPreview
                      ? <img src={companyLogoPreview} alt="Firma logosu önizleme" />
                      : <span className="company-logo-placeholder">+</span>}
                    <span>
                      <strong>{companyLogo ? companyLogo.name : t.chooseLogo}</strong>
                      <small>{t.imageLimit}</small>
                    </span>
                  </span>
                </label>
                <label>
                  {t.email}
                  <input
                    type="email"
                    autoComplete="email"
                    maxLength={255}
                    required
                    disabled={verificationRequired}
                    value={email}
                    onChange={(event) => setEmail(event.target.value)}
                    placeholder={t.emailPlaceholder}
                  />
                </label>
              </>
            )}
            <label>
              {t.username}
              <input
                autoComplete="username"
                minLength={3}
                maxLength={30}
                pattern="[a-zA-Z0-9_]+"
                required
                value={username}
                onChange={(event) => setUsername(event.target.value)}
                placeholder={t.usernamePlaceholder}
              />
            </label>
            <label>
              {t.password}
              <input
                autoComplete={registering ? "new-password" : "current-password"}
                minLength={registering ? 8 : undefined}
                required
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                placeholder={registering ? t.passwordPlaceholderRegister : t.passwordPlaceholderLogin}
              />
            </label>
            {error && <p className="error">{error}</p>}
            <button className="primary-button" type="submit">
              {registering ? (verificationRequired ? t.verifyAndCreate : t.sendCode) : t.login} <span>→</span>
            </button>
            <p className="auth-switch">
              {registering ? t.alreadyHaveAccount : t.newToMimo}
              <button
                type="button"
                onClick={() => {
                  setRegistering((current) => !current);
                  setError("");
                  setCompanyName("");
                  setCompanyAddress("");
                  setEmail("");
                  setVerificationCode("");
                  setVerificationRequired(false);
                  setCompanyLogo(null);
                }}
              >
                {registering ? t.login : t.createAccount}
              </button>
            </p>
          </form>
          <span className="auth-privacy">Mesajların yalnızca senin ve sohbet ettiğin kişiye aittir.</span>
        </section>
      </main>
    );
  }

  return (
    <main className={`app-shell ${activeChat ? "chat-open" : ""}`}>
      <aside className="sidebar">
        <label className="search-box">
          <Icon name="search" size={17} />
          <input
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder={t.search}
          />
        </label>
        <div className="sidebar-content">
          {error && <p className="error sidebar-error">{error}</p>}
          <section className="list-section">
            <div className="section-heading">
              <h2>{t.globalGroups}</h2>
              <span>{chats.filter((chat) => chat.groupChat && chat.groupVisibility === "GLOBAL").length}</span>
              <button className="new-group-button" type="button" onClick={() => setGroupDialogOpen(true)}>{t.newGroup}</button>
            </div>
            {chats.filter((chat) => chat.groupChat
              && chat.groupVisibility === "GLOBAL"
              && `${chat.chatName || ""}`.toLowerCase().includes(search.toLowerCase())).map((chat) => (
              <button
                className={`list-item chat-list-item group-chat-item ${activeChat?.id === chat.id ? "selected" : ""}`}
                key={chat.id}
                onClick={() => openListedChat(chat)}
              >
                <Avatar name={chat.avatarUrl ? { avatarUrl: chat.avatarUrl } : chat.displayName} tone="violet" />
                <span className="list-copy">
                  <strong>{chat.chatName}</strong>
                  <small>{t.globalGroup} · {chat.participants.length} {t.peopleCount}</small>
                </span>
                <span className="chat-chevron">›</span>
              </button>
            ))}
            {!chats.some((chat) => chat.groupChat && chat.groupVisibility === "GLOBAL") && (
              <p className="empty-note">{t.noGlobalGroups}</p>
            )}
          </section>
          <section className="list-section people-section">
            <div className="section-heading">
              <h2>{t.privateGroups}</h2>
              <span>{chats.filter((chat) => chat.groupChat && chat.groupVisibility !== "GLOBAL").length}</span>
            </div>
            {chats.filter((chat) => chat.groupChat
              && chat.groupVisibility !== "GLOBAL"
              && `${chat.chatName || ""}`.toLowerCase().includes(search.toLowerCase())).map((chat) => (
              <button
                className={`list-item chat-list-item group-chat-item ${activeChat?.id === chat.id ? "selected" : ""}`}
                key={chat.id}
                onClick={() => openListedChat(chat)}
              >
                <Avatar name={chat.avatarUrl ? { avatarUrl: chat.avatarUrl } : chat.displayName} tone="violet" />
                <span className="list-copy">
                  <strong>{chat.chatName}</strong>
                  <small>{t.privateGroup} · {chat.participants.length} {t.peopleCount}</small>
                </span>
                <span className="chat-chevron">›</span>
              </button>
            ))}
            {!chats.some((chat) => chat.groupChat && chat.groupVisibility !== "GLOBAL") && (
              <p className="empty-note">{t.noPrivateGroups}</p>
            )}
          </section>
          <section className="list-section">
          <div className="section-heading">
            <h2>{t.chats}</h2><span>{chats.filter((chat) => !chat.groupChat).length}</span>
          </div>
          {chats.filter((chat) => !chat.groupChat && (
          `${chat.chatName || ""} ${chat.otherUsername || ""} ${chat.displayName || ""}`.toLowerCase().includes(search.toLowerCase())
          )).map((chat) => (
            <button
              className={`list-item chat-list-item ${chat.groupChat ? "group-chat-item" : "direct-chat-item"} ${activeChat?.id === chat.id ? "selected" : ""}`}
              key={chat.id}
              onClick={() => setActiveChat(chat)}
            >
              <span className="chat-avatar">
                <Avatar name={chat.avatarUrl ? { avatarUrl: chat.avatarUrl } : chat.displayName} online={chat.online} tone="violet" />
                <span className={`chat-type-mark ${chat.groupChat ? "group" : "direct"}`} aria-label={chat.groupChat ? "Grup" : "Birebir"}>
                  {chat.groupChat ? "•••" : "↔"}
                </span>
              </span>
              <span className="list-copy">
                <strong className={chat.unreadCount > 0 ? "has-unread" : ""}>{chat.chatName || chat.displayName || chat.otherUsername}</strong>
                <small className={`chat-preview ${chat.unreadCount > 0 ? "has-unread" : ""}`}>
                  {chat.lastMessageAt
                    ? `${chat.groupChat && chat.lastMessageSender !== user.username ? `${chat.lastMessageSenderDisplayName || chat.lastMessageSender}: ` : chat.lastMessageSender === user.username ? "Sen: " : ""}${chat.lastMessageContent || (chat.lastMessageFileName ? `📎 ${chat.lastMessageFileName}` : "Medya")}`
                    : chat.groupChat ? `Grup · ${chat.participants.length} kişi` : chat.online ? "Birebir · müsait" : "Birebir sohbet"}
                </small>
              </span>
              {chat.unreadCount > 0
                ? <span className="unread-badge" aria-label={`${chat.unreadCount} okunmamış mesaj`}>{chat.unreadCount > 99 ? "99+" : chat.unreadCount}</span>
                : !chat.groupChat && chat.lastMessageSender === user.username && chat.lastMessageId
                  ? <span className={`chat-read-status ${chat.peerReadThrough >= chat.lastMessageId ? "is-read" : ""}`} aria-label={chat.peerReadThrough >= chat.lastMessageId ? "Okundu" : "Gönderildi"}>✓{chat.peerReadThrough >= chat.lastMessageId ? "✓" : ""}</span>
                  : <span className="chat-chevron">›</span>}
            </button>
          ))}
          {!chats.some((chat) => !chat.groupChat) && <p className="empty-note">{t.noDirectChats}</p>}
          {chats.some((chat) => !chat.groupChat) && !chats.some((chat) => (
            !chat.groupChat &&
            `${chat.chatName || ""} ${chat.otherUsername || ""} ${chat.displayName || ""}`.toLowerCase().includes(search.toLowerCase())
          )) && <p className="empty-note">{t.chatNotFound}</p>}
          </section>
          <section className="list-section people-section">
          <div className="section-heading"><h2>{t.people}</h2><span>{users.length}</span></div>
          {users.filter((person) => `${person.username} ${person.displayName}`.toLowerCase().includes(search.toLowerCase())).map((person) => (
            <div className="list-item person-row" key={person.username}>
              <button
                className="person-row-main"
                type="button"
                onClick={() => showPersonInfo(person)}
                aria-label={`${person.displayName || person.username} bilgilerini aç`}
              >
                <Avatar name={person.avatarUrl ? { avatarUrl: person.avatarUrl } : person.displayName} online={person.online} tone="mint" />
                <span className="list-copy"><strong>{person.displayName || person.username}</strong><small>{person.online ? "Şimdi müsait" : "Çevrimdışı"}</small></span>
              </button>
              <div className="person-actions">
                <button
                  className={`person-actions-trigger ${openActionMenu?.context === "person" && openActionMenu.username === person.username ? "is-open" : ""}`}
                  type="button"
                  aria-label={`${person.displayName || person.username} için işlemler`}
                  aria-expanded={openActionMenu?.context === "person" && openActionMenu.username === person.username}
                  onClick={() => setOpenActionMenu((current) => current?.context === "person" && current.username === person.username
                    ? null
                    : { context: "person", username: person.username })}
                >
                  <span /><span /><span />
                </button>
                {openActionMenu?.context === "person" && openActionMenu.username === person.username && (
                  <div className="person-action-menu">
                    <button type="button" onClick={() => showPersonInfo(person)}>Bilgileri gör</button>
                    <button type="button" onClick={() => { setOpenActionMenu(null); openChat(person.username); }}>Sohbet başlat</button>
                  </div>
                )}
              </div>
            </div>
          ))}
          {users.length === 0 && <p className="empty-note">Şimdilik başka kullanıcı yok.</p>}
          </section>
        </div>
        <footer className="sidebar-footer">
          <div className="profile-card profile-card-bottom">
            <Avatar name={user.avatarUrl ? { avatarUrl: user.avatarUrl } : user.displayName || user.username} online tone="profile" />
            <div className="profile-copy"><strong>Siz</strong></div>
            <div className="profile-actions" ref={profileMenuRef}>
              <button
                className={`profile-menu ${profileMenuOpen ? "is-open" : ""}`}
                type="button"
                aria-label="Profil menüsünü aç"
                aria-expanded={profileMenuOpen}
                onClick={() => setProfileMenuOpen((open) => !open)}
              >
                <span /><span /><span />
              </button>
              {profileMenuOpen && (
                <div className="profile-dropdown">
                  <button type="button" onClick={openProfileEditor}>
                    <span className="dropdown-icon">✎</span>
                    <span><strong>{t.profileEdit}</strong><small>{t.profileEditDetail}</small></span>
                  </button>
                  <div className="profile-language-setting">
                    <span className="dropdown-icon">文</span>
                    <span className="profile-language-copy">
                      <strong>{t.language}</strong>
                      <span className="profile-language-options">
                        <button type="button" className={language === "tr" ? "active" : ""} onClick={() => setLanguage("tr")}>TR</button>
                        <button type="button" className={language === "en" ? "active" : ""} onClick={() => setLanguage("en")}>EN</button>
                      </span>
                    </span>
                  </div>
                  <button type="button" onClick={() => { setProfileMenuOpen(false); logout(); }}>
                    <span className="dropdown-icon">↪</span>
                    <span><strong>{t.logout}</strong><small>{t.logoutDetail}</small></span>
                  </button>
                </div>
              )}
            </div>
          </div>
        </footer>
        {personInfo && createPortal(
          <div className="modal-backdrop person-info-backdrop" onMouseDown={(event) => {
            if (event.target === event.currentTarget && !promotingUsername) setPersonInfo(null);
          }}>
            <section className="profile-modal conversation-info-modal" aria-labelledby="person-info-title">
              <button className="modal-close" type="button" onClick={() => setPersonInfo(null)} aria-label="Kapat">×</button>
              <span className="modal-eyebrow">KİŞİ BİLGİSİ</span>
              <div className="conversation-info-person">
                <Avatar
                  name={personInfo.avatarUrl ? { avatarUrl: personInfo.avatarUrl } : personInfo.displayName || personInfo.username}
                  online={personInfo.online}
                  tone="mint"
                  large
                />
                <div>
                  <h2 id="person-info-title">{personInfo.displayName || personInfo.username}</h2>
                  <p>@{personInfo.username} · {personInfo.online ? "Çevrimiçi" : "Çevrimdışı"}</p>
                </div>
              </div>
              {(personInfo.companyName || personInfo.companyAddress || personInfo.companyLogoUrl) && (
                 <div className="company-info-card">
                   {personInfo.companyLogoUrl && (
                     <img
                       className="company-info-logo"
                       src={personInfo.companyLogoUrl}
                       alt={`${personInfo.companyName || personInfo.displayName} logosu`}
                     />
                   )}
                   <div className="company-info-copy">
                     {personInfo.companyName && <strong>{personInfo.companyName}</strong>}
                     {personInfo.companyAddress && (
                       companyAddressHref(personInfo.companyAddress)
                         ? <a href={companyAddressHref(personInfo.companyAddress)} target="_blank" rel="noopener noreferrer">
                             {personInfo.companyAddress} <span aria-hidden="true">↗</span>
                           </a>
                         : <p>{personInfo.companyAddress}</p>
                     )}
                   </div>
                 </div>
              )}
              {personInfoGroup?.groupChat && (
                personInfo.admin
                  ? <p className="person-info-role">Bu grupta yönetici</p>
                  : personInfoGroup.currentUserAdmin && (
                    <button
                      className="person-info-promote"
                      type="button"
                      disabled={Boolean(promotingUsername)}
                      onClick={() => promoteGroupAdmin(personInfo.username)}
                    >
                      {promotingUsername === personInfo.username ? "Ekleniyor..." : "Bu kişiyi yönetici yap"}
                    </button>
                  )
              )}
              {infoError && <p className="error">{infoError}</p>}
              <div className="modal-actions">
                <button className="cancel-button" type="button" onClick={() => setPersonInfo(null)}>Kapat</button>
                <button
                  className="save-profile-button"
                  type="button"
                  onClick={() => { setPersonInfo(null); openChat(personInfo.username); }}
                >
                  Sohbet aç
                </button>
              </div>
            </section>
          </div>,
          document.body,
        )}
      </aside>

      <section className="conversation">
        {activeChat ? (
          <>
            <header className="conversation-header">
              <button className="mobile-back" onClick={() => setActiveChat(null)} aria-label="Sohbet listesine dön"><Icon name="back" /></button>
              <button
                className="conversation-info-trigger"
                type="button"
                onClick={() => { setInfoError(""); setConversationInfoOpen(true); }}
                aria-label={activeChat.groupChat ? "Grup bilgisini aç" : "Kişi bilgisini aç"}
              >
                <Avatar name={activeChat.avatarUrl ? { avatarUrl: activeChat.avatarUrl } : activeChat.displayName || activeChat.otherUsername} tone="violet" large />
                <span className="conversation-person">
                  <strong>{activeChat.displayName || activeChat.otherUsername}</strong>
                  <span className="muted">
                    {activeChat.online && <span className="status-dot online" />}
                    {activeChat.groupChat ? `${activeChat.participants.length} kişi` : activeChat.online ? "Çevrimiçi" : "Çevrimdışı"}
                  </span>
                </span>
              </button>
              <div className="conversation-secure"><span>♧</span> Uçtan uca sohbet</div>
            </header>
            <div className="message-list" ref={messageListRef} onScroll={handleMessageListScroll}>
              {loadingOlderMessages && (
                <div className="history-status"><span className="upload-spinner" /> Eski mesajlar yükleniyor</div>
              )}
              {!loadingOlderMessages && hasOlderMessages && messages.length > 0 && (
                <div className="history-status">Eski mesajları görmek için yukarı kaydır</div>
              )}
              {messages.map((message, index) => {
                const messageDate = new Date(message.sentAt);
                const previousDate = index > 0 ? new Date(messages[index - 1].sentAt) : null;
                const isNewDay = !previousDate
                  || messageDate.toDateString() !== previousDate.toDateString();
                return (
                  <Fragment key={message.id}>
                    {isNewDay && <div className="conversation-date"><span /> {dateLabel(message.sentAt, language, t)} <span /></div>}
                    <article className={`message ${message.sender === user.username ? "mine" : ""}`}>
                      {activeChat.groupChat && <span className="message-author">{message.senderDisplayName || message.sender}</span>}
                      {message.imageUrl && (
                        <img
                          className="shared-image"
                          src={message.imageUrl}
                          alt="Paylaşılan görsel"
                          loading="eager"
                          onLoad={() => {
                            const list = messageListRef.current;
                            if (list && list.scrollHeight - list.scrollTop - list.clientHeight < 120) {
                              messageListRef.current.scrollTop = messageListRef.current.scrollHeight;
                            }
                          }}
                        />
                      )}
                      {message.fileUrl && (
                        <a className="shared-file" href={message.fileUrl} download>
                          <span className="shared-file-icon"><Icon name="file" size={18} /></span>
                          <span className="shared-file-name">{message.fileName || "Dosya eki"}</span>
                          <span className="shared-file-download" aria-hidden="true">↓</span>
                        </a>
                      )}
                      {message.content && <p>{message.content}</p>}
                      <time>{messageDate.toLocaleTimeString("tr-TR", {
                        hour: "2-digit",
                        minute: "2-digit",
                      })}{message.sender === user.username && (
                        <span className={`message-check ${message.readByRecipient ? "is-read" : ""}`}>
                          {message.readByRecipient ? "✓✓" : "✓"}
                        </span>
                      )}</time>
                    </article>
                  </Fragment>
                );
              })}
              {messages.length === 0 && <div className="empty-conversation"><span className="empty-chat-icon">✳</span><strong>Güzel bir sohbet başlat</strong><p>İlk mesaj senden gelsin. Kısa bir merhaba yeter.</p></div>}
            </div>
            <form className="composer" onSubmit={sendMessage}>
              <input
                ref={imageInputRef}
                className="hidden-input"
                type="file"
                accept="image/png,image/jpeg,.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.rtf,.mp3,.wav,.ogg,.m4a,.mp4,.webm,.mov"
                onChange={shareFile}
              />
              <button
                className="media-button"
                type="button"
                disabled={uploading}
                onClick={() => imageInputRef.current?.click()}
                title="Dosya ekle"
                aria-label="Dosya ekle"
              >
                {uploading ? <span className="upload-spinner" /> : <Icon name="attachment" size={19} />}
              </button>
              <div className="composer-field">
                <input
                  ref={composerInputRef}
                  maxLength={2000}
                  value={draft}
                  onChange={(event) => setDraft(event.target.value)}
                  placeholder={uploading ? "Dosya yükleniyor..." : "Mesaj yaz"}
                  disabled={uploading}
                  aria-label="Mesajını yaz"
                />
              </div>
              <button
                className="send-button"
                type="submit"
                disabled={!draft.trim() || uploading}
                aria-label="Mesajı gönder"
                title="Mesajı gönder"
              >
                <Icon name="send" size={18} />
              </button>
            </form>
          </>
        ) : (
          <div className="welcome-panel">
            <div className="welcome-art">
              <div className="welcome-orbit" />
              <span className="welcome-bubble bubble-left">Selam! <i>✦</i></span>
              <span className="welcome-bubble bubble-right">Nasılsın? <i>♡</i></span>
              <div className="welcome-center">m</div>
              <span className="welcome-spark spark-one">✳</span>
              <span className="welcome-spark spark-two">✦</span>
            </div>
            <span className="welcome-eyebrow">BİR MESAJLA BAŞLAR</span>
            <h2>Günün güzel<br />bir sohbete açılsın.</h2>
            <p>Bir sohbet seç ya da yeni bir kişiyle tanış.<br />Güzel bir merhaba için doğru yerdesin.</p>
            <div className="welcome-people">{users.slice(0, 4).map((person) => <Avatar key={person.username} name={person.avatarUrl ? { avatarUrl: person.avatarUrl } : person.displayName} online={person.online} tone="mint" />)}<span>topluluğuna katıl</span></div>
          </div>
        )}
      </section>
      {profileEditorOpen && (
        <div className="modal-backdrop" onMouseDown={(event) => {
          if (event.target === event.currentTarget && !savingProfile) setProfileEditorOpen(false);
        }}>
          <form className="profile-modal" onSubmit={saveProfile}>
            <button className="modal-close" type="button" onClick={() => setProfileEditorOpen(false)} aria-label="Kapat">×</button>
            <span className="modal-eyebrow">HESABIN</span>
            <h2>Profilini düzenle</h2>
            <p className="modal-intro">Seni tanıtan adı ve profil fotoğrafını güncelle.</p>
            <input
              ref={profileInputRef}
              className="hidden-input"
              type="file"
              accept="image/png,image/jpeg"
              onChange={(event) => {
                setProfileAvatar(event.target.files?.[0] ?? null);
                event.target.value = "";
              }}
            />
            <button className="profile-photo-picker" type="button" onClick={() => profileInputRef.current?.click()}>
              <Avatar name={profilePreview ? { avatarUrl: profilePreview } : profileName || user.username} tone="profile" large />
              <span className="photo-edit-icon"><Icon name="image" size={16} /></span>
              <span className="photo-picker-copy"><strong>Fotoğrafı değiştir</strong><small>JPG veya PNG · en fazla 5 MB</small></span>
            </button>
            <label className="profile-name-field">
              Görünen ad
              <input
                autoFocus
                maxLength={60}
                minLength={1}
                required
                value={profileName}
                onChange={(event) => setProfileName(event.target.value)}
                placeholder="Adın"
              />
            </label>
            <div className="profile-username"><span>Kullanıcı adın</span><strong>@{user.username}</strong><small>Kullanıcı adın değiştirilemez.</small></div>
            {error && <p className="error">{error}</p>}
            <div className="modal-actions">
              <button className="cancel-button" type="button" disabled={savingProfile} onClick={() => setProfileEditorOpen(false)}>Vazgeç</button>
              <button className="save-profile-button" type="submit" disabled={savingProfile || !profileName.trim()}>
                {savingProfile ? "Kaydediliyor..." : "Değişiklikleri kaydet"}
              </button>
            </div>
          </form>
        </div>
      )}
      {groupDialogOpen && (
        <div className="modal-backdrop" onMouseDown={(event) => {
          if (event.target === event.currentTarget && !creatingGroup) setGroupDialogOpen(false);
        }}>
          <form className="profile-modal group-modal" onSubmit={createGroupChat}>
            <button className="modal-close" type="button" onClick={() => setGroupDialogOpen(false)} aria-label="Kapat">×</button>
            <span className="modal-eyebrow">YENİ SOHBET</span>
            <h2>Grup oluştur</h2>
            <p className="modal-intro">En az iki kişi seçerek birlikte sohbete başlayın.</p>
            <label className="profile-name-field">
              Grup adı
              <input
                autoFocus
                maxLength={60}
                required
                value={groupName}
                onChange={(event) => setGroupName(event.target.value)}
                placeholder="Örn. Hafta sonu planı"
              />
            </label>
            <fieldset className="group-visibility-field">
              <legend>Grup görünürlüğü</legend>
              <label>
                <input
                  type="radio"
                  name="groupVisibility"
                  value="PRIVATE"
                  checked={groupVisibility === "PRIVATE"}
                  onChange={() => setGroupVisibility("PRIVATE")}
                />
                <span><strong>Özel</strong><small>Yalnızca eklenen üyeler görebilir</small></span>
              </label>
              <label>
                <input
                  type="radio"
                  name="groupVisibility"
                  value="GLOBAL"
                  checked={groupVisibility === "GLOBAL"}
                  onChange={() => setGroupVisibility("GLOBAL")}
                />
                <span><strong>Global</strong><small>Herkes görebilir ve gruba katılabilir</small></span>
              </label>
            </fieldset>
            <div className="group-member-list">
              {users.map((person) => (
                <label className="group-member-option" key={person.username}>
                  <input
                    type="checkbox"
                    checked={groupMembers.includes(person.username)}
                    onChange={() => setGroupMembers((current) => current.includes(person.username)
                      ? current.filter((username) => username !== person.username)
                      : [...current, person.username])}
                  />
                  <Avatar name={person.avatarUrl ? { avatarUrl: person.avatarUrl } : person.displayName} online={person.online} tone="mint" />
                  <span><strong>{person.displayName || person.username}</strong><small>@{person.username}</small></span>
                </label>
              ))}
            </div>
            {error && <p className="error">{error}</p>}
            <div className="modal-actions">
              <button className="cancel-button" type="button" disabled={creatingGroup} onClick={() => setGroupDialogOpen(false)}>Vazgeç</button>
              <button className="save-profile-button" type="submit" disabled={creatingGroup || !groupName.trim() || groupMembers.length < 2}>
                {creatingGroup ? "Oluşturuluyor..." : "Grubu oluştur"}
              </button>
            </div>
          </form>
        </div>
      )}
      {conversationInfoOpen && activeChat && (
        <div className="modal-backdrop" onMouseDown={(event) => {
          if (event.target === event.currentTarget && !promotingUsername) setConversationInfoOpen(false);
        }}>
          <section className="profile-modal conversation-info-modal" aria-labelledby="conversation-info-title">
            <button className="modal-close" type="button" onClick={() => setConversationInfoOpen(false)} aria-label="Kapat">×</button>
            <span className="modal-eyebrow">{activeChat.groupChat ? "GRUP BİLGİSİ" : "KİŞİ BİLGİSİ"}</span>
            <div className="conversation-info-person">
              {activeChat.groupChat && activeChat.currentUserAdmin ? (
                <>
                  <input
                    ref={groupAvatarInputRef}
                    className="hidden-input"
                    type="file"
                    accept="image/png,image/jpeg"
                    onChange={changeGroupAvatar}
                  />
                  <button
                    className="group-photo-picker"
                    type="button"
                    disabled={uploadingGroupAvatar}
                    onClick={() => groupAvatarInputRef.current?.click()}
                    aria-label="Grup fotoğrafını değiştir"
                  >
                    <Avatar
                      name={activeChat.avatarUrl ? { avatarUrl: activeChat.avatarUrl } : activeChat.displayName}
                      online={activeChat.online}
                      tone="violet"
                      large
                    />
                    <span>{uploadingGroupAvatar ? "Yükleniyor..." : "Fotoğrafı değiştir"}</span>
                  </button>
                </>
              ) : (
                <Avatar
                  name={activeChat.avatarUrl ? { avatarUrl: activeChat.avatarUrl } : activeChat.displayName || activeChat.otherUsername}
                  online={activeChat.online}
                  tone="violet"
                  large
                />
              )}
              <div>
                <h2 id="conversation-info-title">{activeChat.displayName || activeChat.otherUsername}</h2>
                {activeChat.groupChat
                  ? <p>{activeChat.participants.length} üye</p>
                  : <p>@{activeChat.otherUsername} · {activeChat.online ? "Çevrimiçi" : "Çevrimdışı"}</p>}
              </div>
            </div>
            {!activeChat.groupChat && (activeChat.companyName || activeChat.companyAddress || activeChat.companyLogoUrl) && (
              <div className="company-info-card">
                {activeChat.companyLogoUrl && (
                  <img
                    className="company-info-logo"
                    src={activeChat.companyLogoUrl}
                    alt={`${activeChat.companyName || activeChat.displayName} logosu`}
                  />
                )}
                <div className="company-info-copy">
                  {activeChat.companyName && <strong>{activeChat.companyName}</strong>}
                  {activeChat.companyAddress && (
                    companyAddressHref(activeChat.companyAddress)
                      ? <a href={companyAddressHref(activeChat.companyAddress)} target="_blank" rel="noopener noreferrer">
                          {activeChat.companyAddress} <span aria-hidden="true">↗</span>
                        </a>
                      : <p>{activeChat.companyAddress}</p>
                  )}
                </div>
              </div>
            )}
            {activeChat.groupChat && (
              <>
                {activeChat.canClaimAdmin && (
                  <div className="claim-admin-panel">
                    <p>Bu eski grubun yöneticisi henüz belirlenmemiş.</p>
                    <button
                      className="person-info-promote"
                      type="button"
                      disabled={Boolean(promotingUsername)}
                      onClick={claimGroupAdmin}
                    >
                      {promotingUsername === user.username ? "Yetki alınıyor..." : "Yönetici olarak yetkini al"}
                    </button>
                  </div>
                )}
                <h3 className="group-info-heading">Üyeler</h3>
                <div className="group-info-members">
                  {activeChat.participants.map((participant) => (
                    <div className="group-info-member" key={participant.username}>
                      <button
                        className="group-info-member-main"
                        type="button"
                        onClick={() => {
                          setConversationInfoOpen(false);
                          showPersonInfo(participant, activeChat);
                        }}
                        aria-label={`${participant.displayName || participant.username} bilgilerini aç`}
                      >
                        <Avatar
                          name={participant.avatarUrl ? { avatarUrl: participant.avatarUrl } : participant.displayName}
                          online={participant.online}
                          tone="mint"
                        />
                        <span className="group-info-member-copy">
                          <strong>{participant.displayName || participant.username}</strong>
                          <small>@{participant.username}</small>
                        </span>
                      </button>
                      <div className="person-actions">
                        {participant.admin && <span className="admin-badge">Yönetici</span>}
                        <button
                          className={`person-actions-trigger ${openActionMenu?.context === "group" && openActionMenu.username === participant.username ? "is-open" : ""}`}
                          type="button"
                          aria-label={`${participant.displayName || participant.username} için grup işlemleri`}
                          aria-expanded={openActionMenu?.context === "group" && openActionMenu.username === participant.username}
                          onClick={() => setOpenActionMenu((current) => current?.context === "group" && current.username === participant.username
                            ? null
                            : { context: "group", username: participant.username })}
                        >
                          <span /><span /><span />
                        </button>
                        {openActionMenu?.context === "group" && openActionMenu.username === participant.username && (
                          <div className="person-action-menu">
                            <button type="button" onClick={() => {
                              setConversationInfoOpen(false);
                              showPersonInfo(participant, activeChat);
                            }}>Kişi bilgisi</button>
                            {activeChat.currentUserAdmin && !participant.admin && (
                              <button
                                type="button"
                                disabled={Boolean(promotingUsername)}
                                onClick={() => { setOpenActionMenu(null); promoteGroupAdmin(participant.username); }}
                              >
                                {promotingUsername === participant.username ? "Ekleniyor..." : "Yönetici yap"}
                              </button>
                            )}
                          </div>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              </>
            )}
            {infoError && <p className="error">{infoError}</p>}
          </section>
        </div>
      )}
    </main>
  );
}
