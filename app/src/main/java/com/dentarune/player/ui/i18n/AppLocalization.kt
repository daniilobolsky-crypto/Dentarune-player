package com.dentarune.player.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.dentarune.player.data.model.AlbumSortField
import com.dentarune.player.data.model.AppThemeMode
import com.dentarune.player.data.model.ArtistSortField
import com.dentarune.player.data.model.GlowThemeMode
import com.dentarune.player.data.model.PlaylistSortField
import com.dentarune.player.data.model.SortOrder
import com.dentarune.player.data.model.StatsPeriod
import com.dentarune.player.data.model.TrackSortField
import kotlin.math.abs

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val badge: String
) {
    RU("ru", "Русский", "RU"),
    EN("en", "English", "EN"),
    ZH_TW("zh-TW", "繁體中文", "TW"),
    JA("ja", "日本語", "JP"),
    DE("de", "Deutsch", "DE"),
    ES("es", "Español", "ES"),
    FR("fr", "Français", "FR"),
    ID("id", "Indonesia", "ID"),
    IT("it", "Italiano", "IT"),
    PL("pl", "Polski", "PL"),
    PT("pt", "Português", "PT"),
    KO("ko", "한국어", "KR");

    val nativeLabel: String
        get() = nativeName

    companion object {
        fun fromCode(code: String?): AppLanguage {
            if (code.isNullOrBlank()) return EN
            val normalized = code.trim().replace('_', '-')
            return when {
                normalized.equals("in", ignoreCase = true) -> ID
                normalized.startsWith("zh", ignoreCase = true) -> ZH_TW
                normalized.startsWith("pt", ignoreCase = true) -> PT
                else -> values().find {
                    it.code.equals(normalized, ignoreCase = true) ||
                        it.name.equals(normalized, ignoreCase = true) ||
                        normalized.startsWith("${it.code}-", ignoreCase = true)
                } ?: EN
            }
        }
    }
}

enum class PluralCategory {
    ONE,
    FEW,
    MANY,
    OTHER
}

@Immutable
data class PluralForms(
    val other: String,
    val one: String? = null,
    val few: String? = null,
    val many: String? = null
) {
    fun format(language: AppLanguage, quantity: Int): String {
        val category = AppPlurals.categoryFor(language, quantity)
        val pattern = when (category) {
            PluralCategory.ONE -> one ?: other
            PluralCategory.FEW -> few ?: other
            PluralCategory.MANY -> many ?: other
            PluralCategory.OTHER -> other
        }
        return String.format(java.util.Locale.ROOT, pattern, quantity)
    }
}

object AppPlurals {

    fun categoryFor(language: AppLanguage, quantity: Int): PluralCategory {
        val n = abs(quantity)
        val mod10 = n % 10
        val mod100 = n % 100
        return when (language) {
            AppLanguage.RU -> when {
                mod10 == 1 && mod100 != 11 -> PluralCategory.ONE
                mod10 in 2..4 && mod100 !in 12..14 -> PluralCategory.FEW
                else -> PluralCategory.MANY
            }
            AppLanguage.PL -> when {
                n == 1 -> PluralCategory.ONE
                mod10 in 2..4 && mod100 !in 12..14 -> PluralCategory.FEW
                n != 1 && (mod10 in 0..1 || mod10 in 5..9 || mod100 in 12..14) -> PluralCategory.MANY
                else -> PluralCategory.OTHER
            }
            AppLanguage.FR, AppLanguage.PT -> when {
                n == 0 || n == 1 -> PluralCategory.ONE
                n != 0 && n % 1_000_000 == 0 -> PluralCategory.MANY
                else -> PluralCategory.OTHER
            }
            AppLanguage.ES, AppLanguage.IT -> when {
                n == 1 -> PluralCategory.ONE
                n != 0 && n % 1_000_000 == 0 -> PluralCategory.MANY
                else -> PluralCategory.OTHER
            }
            AppLanguage.EN, AppLanguage.DE -> if (n == 1) PluralCategory.ONE else PluralCategory.OTHER
            AppLanguage.ZH_TW, AppLanguage.JA, AppLanguage.KO, AppLanguage.ID -> PluralCategory.OTHER
        }
    }

    fun categoryForDecimal(language: AppLanguage, quantity: Double): PluralCategory {
        val absVal = abs(quantity)
        val intPart = absVal.toInt()
        val hasFraction = abs(absVal - intPart.toDouble()) > 1e-6
        if (!hasFraction) {
            return categoryFor(language, intPart)
        }
        return PluralCategory.OTHER
    }
}

@Immutable
data class AppStrings(
    val language: AppLanguage,
    val appTitle: String,
    val shuffleMusic: String,
    val listenTogether: String,
    val searchPlaceholder: String,
    val settingsTitle: String,
    val settingsSubtitle: String,
    val statsTitle: String,
    val statsSubtitle: String,
    val lyricsPreloadTitle: String,
    val lyricsClearCacheButton: String,
    val queueLabel: String,
    val lyricsLabel: String,
    val syncedBadge: String,
    val unsyncedBadge: String,
    val addToPlaylistTitle: String,
    val createNewPlaylist: String,
    val alreadyInPlaylist: String,
    val removeFromPlaylist: String,
    val skipDuplicatesWarningTitle: String,
    val skipDuplicatesAction: String,
    val cancelAction: String,
    val selectAll: String,
    val reset: String,
    val tracksPlurals: PluralForms,
    val albumsPlurals: PluralForms,
    val artistsPlurals: PluralForms,
    val playlistsPlurals: PluralForms,
    val secondsPlurals: PluralForms,
    val minutesPlurals: PluralForms,
    val daysPlurals: PluralForms,
    val filesPlurals: PluralForms,
    val peersPlurals: PluralForms
) {

    val editMetadataAction: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить данные"
            AppLanguage.EN -> "Edit Tags"
            AppLanguage.ZH_TW -> "編輯標籤"
            AppLanguage.JA -> "タグを編集"
            AppLanguage.DE -> "Tags bearbeiten"
            AppLanguage.ES -> "Editar etiquetas"
            AppLanguage.FR -> "Modifier les tags"
            AppLanguage.ID -> "Edit Tag"
            AppLanguage.IT -> "Modifica tag"
            AppLanguage.PL -> "Edytuj tagi"
            AppLanguage.PT -> "Editar tags"
            AppLanguage.KO -> "태그 편집"
        }

    val editTrackTagsTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Редактирование трека"
            AppLanguage.EN -> "Edit Track Tags"
            AppLanguage.ZH_TW -> "編輯歌曲標籤"
            AppLanguage.JA -> "トラック情報の編集"
            AppLanguage.DE -> "Titel-Tags bearbeiten"
            AppLanguage.ES -> "Editar etiquetas de pista"
            AppLanguage.FR -> "Modifier les tags du morceau"
            AppLanguage.ID -> "Edit Tag Lagu"
            AppLanguage.IT -> "Modifica tag traccia"
            AppLanguage.PL -> "Edycja tagów utworu"
            AppLanguage.PT -> "Editar tags da faixa"
            AppLanguage.KO -> "트랙 태그 편집"
        }

    val tagFieldTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Название"
            AppLanguage.EN -> "Title"
            AppLanguage.ZH_TW -> "標題"
            AppLanguage.JA -> "タイトル"
            AppLanguage.DE -> "Titel"
            AppLanguage.ES -> "Título"
            AppLanguage.FR -> "Titre"
            AppLanguage.ID -> "Judul"
            AppLanguage.IT -> "Titolo"
            AppLanguage.PL -> "Tytuł"
            AppLanguage.PT -> "Título"
            AppLanguage.KO -> "제목"
        }

    val tagFieldArtist: String
        get() = when (language) {
            AppLanguage.RU -> "Исполнитель"
            AppLanguage.EN -> "Artist"
            AppLanguage.ZH_TW -> "演出者"
            AppLanguage.JA -> "アーティスト"
            AppLanguage.DE -> "Künstler"
            AppLanguage.ES -> "Artista"
            AppLanguage.FR -> "Artiste"
            AppLanguage.ID -> "Artis"
            AppLanguage.IT -> "Artista"
            AppLanguage.PL -> "Wykonawca"
            AppLanguage.PT -> "Artista"
            AppLanguage.KO -> "아티스트"
        }

    val tagFieldAlbum: String
        get() = when (language) {
            AppLanguage.RU -> "Альбом"
            AppLanguage.EN -> "Album"
            AppLanguage.ZH_TW -> "專輯"
            AppLanguage.JA -> "アルバム"
            AppLanguage.DE -> "Album"
            AppLanguage.ES -> "Álbum"
            AppLanguage.FR -> "Album"
            AppLanguage.ID -> "Album"
            AppLanguage.IT -> "Album"
            AppLanguage.PL -> "Album"
            AppLanguage.PT -> "Álbum"
            AppLanguage.KO -> "앨범"
        }

    val tagFieldAlbumArtist: String
        get() = when (language) {
            AppLanguage.RU -> "Исполнитель альбома"
            AppLanguage.EN -> "Album Artist"
            AppLanguage.ZH_TW -> "專輯演出者"
            AppLanguage.JA -> "アルバムアーティスト"
            AppLanguage.DE -> "Album-Künstler"
            AppLanguage.ES -> "Artista del álbum"
            AppLanguage.FR -> "Artiste de l'album"
            AppLanguage.ID -> "Artis Album"
            AppLanguage.IT -> "Artista album"
            AppLanguage.PL -> "Wykonawca albumu"
            AppLanguage.PT -> "Artista do álbum"
            AppLanguage.KO -> "앨범 아티스트"
        }

    val tagFieldYear: String
        get() = when (language) {
            AppLanguage.RU -> "Год"
            AppLanguage.EN -> "Year"
            AppLanguage.ZH_TW -> "年份"
            AppLanguage.JA -> "年"
            AppLanguage.DE -> "Jahr"
            AppLanguage.ES -> "Año"
            AppLanguage.FR -> "Année"
            AppLanguage.ID -> "Tahun"
            AppLanguage.IT -> "Anno"
            AppLanguage.PL -> "Rok"
            AppLanguage.PT -> "Ano"
            AppLanguage.KO -> "연도"
        }

    val tagFieldTrackNumber: String
        get() = when (language) {
            AppLanguage.RU -> "Номер трека"
            AppLanguage.EN -> "Track Number"
            AppLanguage.ZH_TW -> "音軌編號"
            AppLanguage.JA -> "トラック番号"
            AppLanguage.DE -> "Titelnummer"
            AppLanguage.ES -> "Número de pista"
            AppLanguage.FR -> "Numéro de piste"
            AppLanguage.ID -> "Nomor Trek"
            AppLanguage.IT -> "Numero traccia"
            AppLanguage.PL -> "Numer utworu"
            AppLanguage.PT -> "Número da faixa"
            AppLanguage.KO -> "트랙 번호"
        }

    val tagFieldTrackTotal: String
        get() = when (language) {
            AppLanguage.RU -> "Всего треков"
            AppLanguage.EN -> "Total Tracks"
            AppLanguage.ZH_TW -> "總音軌數"
            AppLanguage.JA -> "総トラック数"
            AppLanguage.DE -> "Gesamttitel"
            AppLanguage.ES -> "Total de pistas"
            AppLanguage.FR -> "Pistes au total"
            AppLanguage.ID -> "Total Trek"
            AppLanguage.IT -> "Tracce totali"
            AppLanguage.PL -> "Łącznie utworów"
            AppLanguage.PT -> "Total de faixas"
            AppLanguage.KO -> "총 트랙 수"
        }

    val tagFieldDiscNumber: String
        get() = when (language) {
            AppLanguage.RU -> "Номер диска"
            AppLanguage.EN -> "Disc Number"
            AppLanguage.ZH_TW -> "光碟編號"
            AppLanguage.JA -> "ディスク番号"
            AppLanguage.DE -> "CD-Nummer"
            AppLanguage.ES -> "Número de disco"
            AppLanguage.FR -> "Numéro de disque"
            AppLanguage.ID -> "Nomor Disk"
            AppLanguage.IT -> "Numero disco"
            AppLanguage.PL -> "Numer płyty"
            AppLanguage.PT -> "Número do disco"
            AppLanguage.KO -> "디스크 번호"
        }

    val tagFieldDiscTotal: String
        get() = when (language) {
            AppLanguage.RU -> "Всего дисков"
            AppLanguage.EN -> "Total Discs"
            AppLanguage.ZH_TW -> "總光碟數"
            AppLanguage.JA -> "総ディスク数"
            AppLanguage.DE -> "Gesamtdiscs"
            AppLanguage.ES -> "Total de discos"
            AppLanguage.FR -> "Disques au total"
            AppLanguage.ID -> "Total Disk"
            AppLanguage.IT -> "Dischi totali"
            AppLanguage.PL -> "Łącznie płyt"
            AppLanguage.PT -> "Total de discos"
            AppLanguage.KO -> "총 디스크 수"
        }

    val tagFieldGenre: String
        get() = when (language) {
            AppLanguage.RU -> "Жанр"
            AppLanguage.EN -> "Genre"
            AppLanguage.ZH_TW -> "曲風"
            AppLanguage.JA -> "ジャンル"
            AppLanguage.DE -> "Genre"
            AppLanguage.ES -> "Género"
            AppLanguage.FR -> "Genre"
            AppLanguage.ID -> "Genre"
            AppLanguage.IT -> "Genere"
            AppLanguage.PL -> "Gatunek"
            AppLanguage.PT -> "Gênero"
            AppLanguage.KO -> "장르"
        }

    val tagFieldComposer: String
        get() = when (language) {
            AppLanguage.RU -> "Композитор"
            AppLanguage.EN -> "Composer"
            AppLanguage.ZH_TW -> "作曲者"
            AppLanguage.JA -> "作曲者"
            AppLanguage.DE -> "Komponist"
            AppLanguage.ES -> "Compositor"
            AppLanguage.FR -> "Compositeur"
            AppLanguage.ID -> "Komposer"
            AppLanguage.IT -> "Compositore"
            AppLanguage.PL -> "Kompozytor"
            AppLanguage.PT -> "Compositor"
            AppLanguage.KO -> "작곡가"
        }

    val tagFieldComment: String
        get() = when (language) {
            AppLanguage.RU -> "Комментарий"
            AppLanguage.EN -> "Comment"
            AppLanguage.ZH_TW -> "備註"
            AppLanguage.JA -> "コメント"
            AppLanguage.DE -> "Kommentar"
            AppLanguage.ES -> "Comentario"
            AppLanguage.FR -> "Commentaire"
            AppLanguage.ID -> "Komentar"
            AppLanguage.IT -> "Commento"
            AppLanguage.PL -> "Komentarz"
            AppLanguage.PT -> "Comentário"
            AppLanguage.KO -> "댓글"
        }

    val tagFieldLyrics: String
        get() = when (language) {
            AppLanguage.RU -> "Текст песни (тег)"
            AppLanguage.EN -> "Lyrics Tag"
            AppLanguage.ZH_TW -> "歌詞標籤"
            AppLanguage.JA -> "歌詞タグ"
            AppLanguage.DE -> "Liedtext-Tag"
            AppLanguage.ES -> "Etiqueta de letra"
            AppLanguage.FR -> "Tag des paroles"
            AppLanguage.ID -> "Tag Lirik"
            AppLanguage.IT -> "Tag testo"
            AppLanguage.PL -> "Tag tekstu utworu"
            AppLanguage.PT -> "Tag da letra"
            AppLanguage.KO -> "가사 태그"
        }

    val tagFieldCover: String
        get() = when (language) {
            AppLanguage.RU -> "Обложка трека"
            AppLanguage.EN -> "Cover Artwork"
            AppLanguage.ZH_TW -> "封面圖片"
            AppLanguage.JA -> "カバーアート"
            AppLanguage.DE -> "Cover-Bild"
            AppLanguage.ES -> "Portada del álbum"
            AppLanguage.FR -> "Pochette"
            AppLanguage.ID -> "Sampul Album"
            AppLanguage.IT -> "Copertina"
            AppLanguage.PL -> "Okładka"
            AppLanguage.PT -> "Capa do álbum"
            AppLanguage.KO -> "커버 아트"
        }

    val tagCoverLargeWarning: String
        get() = when (language) {
            AppLanguage.RU -> "Исходное изображение очень крупное. Оно будет автоматически уменьшено до 1200×1200 px для экономии места."
            AppLanguage.EN -> "The source image is very large. It will be scaled down to 1200×1200 px to save space."
            AppLanguage.ZH_TW -> "來源圖片過大，將自動縮放至 1200×1200 px 以節省空間。"
            AppLanguage.JA -> "元の画像が大きすぎます。容量節約のため 1200×1200 px に自動縮小されます。"
            AppLanguage.DE -> "Das Originalbild ist sehr groß. Es wird auf 1200×1200 px verkleinert, um Speicherplatz zu sparen."
            AppLanguage.ES -> "La imagen de origen es muy grande. Se reducirá a 1200×1200 px para ahorrar espacio."
            AppLanguage.FR -> "L'image source est très volumineuse. Elle sera réduite à 1200×1200 px pour économiser de l'espace."
            AppLanguage.ID -> "Gambar sumber sangat besar. Gambar akan diskalakan ke 1200×1200 px untuk menghemat ruang."
            AppLanguage.IT -> "L'immagine sorgente è molto grande. Verrà ridotta a 1200×1200 px per risparmiare spazio."
            AppLanguage.PL -> "Obraz źródłowy jest bardzo duży. Zostanie zmniejszony do 1200×1200 px, aby zaoszczędzić miejsce."
            AppLanguage.PT -> "A imagem de origem é muito grande. Ela será reduzida para 1200×1200 px para economizar espaço."
            AppLanguage.KO -> "원본 이미지가 너무 큽니다. 용량 절약을 위해 1200×1200 px 크기로 자동 축소됩니다."
        }

    val tagSaveAction: String
        get() = when (language) {
            AppLanguage.RU -> "Сохранить теги"
            AppLanguage.EN -> "Save Tags"
            AppLanguage.ZH_TW -> "儲存標籤"
            AppLanguage.JA -> "タグを保存"
            AppLanguage.DE -> "Tags speichern"
            AppLanguage.ES -> "Guardar etiquetas"
            AppLanguage.FR -> "Enregistrer les tags"
            AppLanguage.ID -> "Simpan Tag"
            AppLanguage.IT -> "Salva tag"
            AppLanguage.PL -> "Zapisz tagi"
            AppLanguage.PT -> "Salvar tags"
            AppLanguage.KO -> "태그 저장"
        }

    val tagSaveSuccess: String
        get() = when (language) {
            AppLanguage.RU -> "Теги успешно сохранены в файл"
            AppLanguage.EN -> "Tags successfully saved to file"
            AppLanguage.ZH_TW -> "標籤已成功儲存至檔案"
            AppLanguage.JA -> "ファイルにタグを正常に保存しました"
            AppLanguage.DE -> "Tags erfolgreich in Datei gespeichert"
            AppLanguage.ES -> "Etiquetas guardadas con éxito en el archivo"
            AppLanguage.FR -> "Tags enregistrés avec succès dans le fichier"
            AppLanguage.ID -> "Tag berhasil disimpan ke file"
            AppLanguage.IT -> "Tag salvati con successo nel file"
            AppLanguage.PL -> "Tagi zostały pomyślnie zapisane w pliku"
            AppLanguage.PT -> "Tags salvas com sucesso no arquivo"
            AppLanguage.KO -> "태그가 파일에 성공적으로 저장되었습니다"
        }

    val tagSaveErrorNoPermission: String
        get() = when (language) {
            AppLanguage.RU -> "Нет разрешения на запись в аудиофайл"
            AppLanguage.EN -> "No permission to write to audio file"
            AppLanguage.ZH_TW -> "沒有音訊檔案的寫入權限"
            AppLanguage.JA -> "音声ファイルへの書き込み権限がありません"
            AppLanguage.DE -> "Keine Berechtigung zum Schreiben in die Audiodatei"
            AppLanguage.ES -> "Sin permiso para escribir en el archivo de audio"
            AppLanguage.FR -> "Aucune autorisation d'écriture dans le fichier audio"
            AppLanguage.ID -> "Tidak ada izin untuk menulis ke file audio"
            AppLanguage.IT -> "Nessun permesso di scrittura sul file audio"
            AppLanguage.PL -> "Brak uprawnień do zapisu w pliku audio"
            AppLanguage.PT -> "Sem permissão para gravar no arquivo de áudio"
            AppLanguage.KO -> "오디오 파일 쓰기 권한이 없습니다"
        }

    val tagSaveErrorReadOnly: String
        get() = when (language) {
            AppLanguage.RU -> "Файл доступен только для чтения"
            AppLanguage.EN -> "File is read-only"
            AppLanguage.ZH_TW -> "檔案為唯讀狀態"
            AppLanguage.JA -> "ファイルは読み取り専用です"
            AppLanguage.DE -> "Datei ist schreibgeschützt"
            AppLanguage.ES -> "El archivo es de solo lectura"
            AppLanguage.FR -> "Le fichier est en lecture seule"
            AppLanguage.ID -> "File hanya-baca"
            AppLanguage.IT -> "Il file è di sola lettura"
            AppLanguage.PL -> "Plik jest tylko do odczytu"
            AppLanguage.PT -> "O arquivo é somente leitura"
            AppLanguage.KO -> "읽기 전용 파일입니다"
        }

    val tagSaveErrorUnsupported: String
        get() = when (language) {
            AppLanguage.RU -> "Формат файла не поддерживается для записи"
            AppLanguage.EN -> "File format is not supported for writing"
            AppLanguage.ZH_TW -> "不支援寫入此檔案格式"
            AppLanguage.JA -> "このファイル形式への書き込みはサポートされていません"
            AppLanguage.DE -> "Dateiformat wird beim Schreiben nicht unterstützt"
            AppLanguage.ES -> "Formato de archivo no compatible para escritura"
            AppLanguage.FR -> "Format de fichier non pris en charge pour l'écriture"
            AppLanguage.ID -> "Format file tidak didukung untuk penulisan"
            AppLanguage.IT -> "Formato file non supportato per la scrittura"
            AppLanguage.PL -> "Format pliku nie jest obsługiwany do zapisu"
            AppLanguage.PT -> "Formato de arquivo não suportado para gravação"
            AppLanguage.KO -> "쓰기가 지원되지 않는 파일 형식입니다"
        }

    val tagSaveErrorStorage: String
        get() = when (language) {
            AppLanguage.RU -> "Недостаточно места на накопителе для безопасной записи"
            AppLanguage.EN -> "Insufficient free storage for safe atomic write"
            AppLanguage.ZH_TW -> "儲存空間不足，無法進行安全寫入"
            AppLanguage.JA -> "安全な書き込みに必要な空き容量が不足しています"
            AppLanguage.DE -> "Nicht genügend freier Speicherplatz für sicheres Schreiben"
            AppLanguage.ES -> "Espacio insuficiente para una escritura segura"
            AppLanguage.FR -> "Espace de stockage insuffisant pour une écriture sécurisée"
            AppLanguage.ID -> "Penyimpanan tidak cukup untuk penulisan aman"
            AppLanguage.IT -> "Spazio di archiviazione insufficiente per la scrittura sicura"
            AppLanguage.PL -> "Za mało wolnego miejsca na bezpieczny zapis"
            AppLanguage.PT -> "Espaço livre insuficiente para gravação segura"
            AppLanguage.KO -> "안전한 쓰기를 위한 저장 공간이 부족합니다"
        }

    val tagSaveErrorDrm: String
        get() = when (language) {
            AppLanguage.RU -> "Файл защищён DRM и не может быть изменён"
            AppLanguage.EN -> "File is DRM-protected and cannot be modified"
            AppLanguage.ZH_TW -> "此檔案受 DRM 保護，無法修改"
            AppLanguage.JA -> "DRM 保護されているため変更できません"
            AppLanguage.DE -> "Datei ist DRM-geschützt und kann nicht geändert werden"
            AppLanguage.ES -> "El archivo está protegido por DRM y no se puede modificar"
            AppLanguage.FR -> "Le fichier est protégé par DRM et ne peut être modifié"
            AppLanguage.ID -> "File dilindungi DRM dan tidak dapat diubah"
            AppLanguage.IT -> "Il file è protetto da DRM e non может essere modificato"
            AppLanguage.PL -> "Plik jest chroniony przez DRM i nie można go modyfikować"
            AppLanguage.PT -> "O arquivo é protegido por DRM e não pode ser modificado"
            AppLanguage.KO -> "DRM으로 보호된 파일이므로 수정할 수 없습니다"
        }

    val tagSaveErrorSdCard: String
        get() = when (language) {
            AppLanguage.RU -> "Запись на съёмную SD-карту ограничена системой Android"
            AppLanguage.EN -> "Writing to removable SD card is restricted by Android"
            AppLanguage.ZH_TW -> "Android 系統限制寫入外接 SD 卡"
            AppLanguage.JA -> "Android の制限により SD カードへの書き込みが制限されています"
            AppLanguage.DE -> "Schreiben auf externe SD-Karte wird von Android eingeschränkt"
            AppLanguage.ES -> "Android restringe la escritura en tarjetas SD extraíbles"
            AppLanguage.FR -> "L'écriture sur carte SD amovible est restreinte par Android"
            AppLanguage.ID -> "Penulisan ke kartu SD dibatasi oleh Android"
            AppLanguage.IT -> "La scrittura su scheda SD rimovibile è limitata da Android"
            AppLanguage.PL -> "Zapis na wymiennej karcie SD jest ograniczony przez system Android"
            AppLanguage.PT -> "A gravação no cartão SD removível é restrita pelo Android"
            AppLanguage.KO -> "Android 시스템 정책으로 인해 외장 SD 카드 쓰기가 제한됩니다"
        }

    val tagSaveErrorVerify: String
        get() = when (language) {
            AppLanguage.RU -> "Ошибка верификации записанных тегов; исходный файл сохранён без изменений"
            AppLanguage.EN -> "Verification failed after writing; original file preserved untouched"
            AppLanguage.ZH_TW -> "寫入後驗證失敗，原始檔案已完整保留"
            AppLanguage.JA -> "書き込み後の検証に失敗しました。元のファイルは変更されていません"
            AppLanguage.DE -> "Überprüfung nach dem Schreiben fehlgeschlagen; Originaldatei unverändert"
            AppLanguage.ES -> "Error de verificación tras escribir; el archivo original no cambió"
            AppLanguage.FR -> "Échec de la vérification après écriture ; le fichier original est intact"
            AppLanguage.ID -> "Verifikasi gagal setelah penulisan; file asli tetap utuh"
            AppLanguage.IT -> "Verifica fallita dopo la scrittura; il file originale è intatto"
            AppLanguage.PL -> "Błąd weryfikacji po zapisie; oryginalny plik zachowano bez zmian"
            AppLanguage.PT -> "Falha na verificação após gravação; arquivo original mantido intacto"
            AppLanguage.KO -> "쓰기 후 검증에 실패했습니다. 원본 파일은 손상 없이 유지되었습니다"
        }

    val tagAutoFillAction: String
        get() = when (language) {
            AppLanguage.RU -> "Заполнить из имени файла"
            AppLanguage.EN -> "Auto-fill from filename"
            AppLanguage.ZH_TW -> "從檔名自動填入"
            AppLanguage.JA -> "ファイル名から自動入力"
            AppLanguage.DE -> "Aus Dateinamen ausfüllen"
            AppLanguage.ES -> "Rellenar desde el nombre del archivo"
            AppLanguage.FR -> "Remplir depuis le nom de fichier"
            AppLanguage.ID -> "Isi otomatis dari nama file"
            AppLanguage.IT -> "Compila da nome file"
            AppLanguage.PL -> "Uzupełnij z nazwy pliku"
            AppLanguage.PT -> "Preencher a partir do nome do arquivo"
            AppLanguage.KO -> "파일 이름에서 자동 입력"
        }

    fun tagAutoNumberAppliedToast(total: Int): String = when (language) {
        AppLanguage.RU -> "Номера треков расставлены по порядку (1..$total)"
        AppLanguage.EN -> "Track numbers assigned sequentially (1..$total)"
        AppLanguage.ZH_TW -> "已按順序指定音軌編號（1..$total）"
        AppLanguage.JA -> "トラック番号を連番で設定しました（1..$total）"
        AppLanguage.DE -> "Titelnummern fortlaufend zugewiesen (1..$total)"
        AppLanguage.ES -> "Pistas numeradas en orden (1..$total)"
        AppLanguage.FR -> "Numéros de piste attribués dans l'ordre (1..$total)"
        AppLanguage.ID -> "Nomor trek diatur berurutan (1..$total)"
        AppLanguage.IT -> "Numeri di traccia assegnati in sequenza (1..$total)"
        AppLanguage.PL -> "Numery utworów przypisano po kolei (1..$total)"
        AppLanguage.PT -> "Faixas numeradas em sequência (1..$total)"
        AppLanguage.KO -> "트랙 번호가 순서대로 부여되었습니다 (1..$total)"
    }

    fun tagBatchSummaryToast(saved: Int, total: Int): String = when (language) {
        AppLanguage.RU -> "Сохранено: $saved из $total треков"
        AppLanguage.EN -> "Saved: $saved of $total tracks"
        AppLanguage.ZH_TW -> "已儲存: $saved / $total 首歌"
        AppLanguage.JA -> "保存完了: $saved / $total 曲"
        AppLanguage.DE -> "Gespeichert: $saved von $total Titeln"
        AppLanguage.ES -> "Guardadas: $saved de $total pistas"
        AppLanguage.FR -> "Enregistré: $saved sur $total morceaux"
        AppLanguage.ID -> "Tersimpan: $saved dari $total trek"
        AppLanguage.IT -> "Salvate: $saved su $total tracce"
        AppLanguage.PL -> "Zapisano: $saved z $total utworów"
        AppLanguage.PT -> "Salvo: $saved de $total faixas"
        AppLanguage.KO -> "저장 완료: $saved / ${total}곡"
    }

    val discardInputConfirmTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Отменить ввод?"
            AppLanguage.EN -> "Discard input?"
            AppLanguage.ZH_TW -> "捨棄輸入？"
            AppLanguage.JA -> "入力を破棄しますか？"
            AppLanguage.DE -> "Eingabe verwerfen?"
            AppLanguage.ES -> "¿Descartar entrada?"
            AppLanguage.FR -> "Abandonner la saisie ?"
            AppLanguage.ID -> "Batalkan input?"
            AppLanguage.IT -> "Ignorare l'inserimento?"
            AppLanguage.PL -> "Odrzucić wprowadzone dane?"
            AppLanguage.PT -> "Descartar entrada?"
            AppLanguage.KO -> "입력을 취소할까요?"
        }

    val discardInputConfirmMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Введённый поисковый запрос будет потерян."
            AppLanguage.EN -> "The search query you entered will be lost."
            AppLanguage.ZH_TW -> "您輸入的搜尋查詢將會遺失。"
            AppLanguage.JA -> "入力した検索クエリは失われます。"
            AppLanguage.DE -> "Die eingegebene Suchanfrage geht verloren."
            AppLanguage.ES -> "La consulta de búsqueda introducida se perderá."
            AppLanguage.FR -> "La requête de recherche saisie sera perdue."
            AppLanguage.ID -> "Kueri pencarian yang dimasukkan akan hilang."
            AppLanguage.IT -> "La query di ricerca inserita andrà persa."
            AppLanguage.PL -> "Wprowadzone zapytanie zostanie utracone."
            AppLanguage.PT -> "A consulta de pesquisa inserida será perdida."
            AppLanguage.KO -> "입력한 검색어가 손실됩니다."
        }

    val discardAction: String
        get() = when (language) {
            AppLanguage.RU -> "Отменить"
            AppLanguage.EN -> "Discard"
            AppLanguage.ZH_TW -> "捨棄"
            AppLanguage.JA -> "破棄"
            AppLanguage.DE -> "Verwerfen"
            AppLanguage.ES -> "Descartar"
            AppLanguage.FR -> "Abandonner"
            AppLanguage.ID -> "Buang"
            AppLanguage.IT -> "Ignora"
            AppLanguage.PL -> "Odrzuć"
            AppLanguage.PT -> "Descartar"
            AppLanguage.KO -> "취소"
        }

    val keepEditingAction: String
        get() = when (language) {
            AppLanguage.RU -> "Остаться"
            AppLanguage.EN -> "Keep editing"
            AppLanguage.ZH_TW -> "繼續編輯"
            AppLanguage.JA -> "編集を続ける"
            AppLanguage.DE -> "Weiter bearbeiten"
            AppLanguage.ES -> "Seguir editando"
            AppLanguage.FR -> "Continuer la saisie"
            AppLanguage.ID -> "Lanjutkan edit"
            AppLanguage.IT -> "Continua a modificare"
            AppLanguage.PL -> "Kontynuuj edycję"
            AppLanguage.PT -> "Continuar editando"
            AppLanguage.KO -> "계속 편집"
        }

    val flagMenuChangeLyrics: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить текст"
            AppLanguage.EN -> "Change lyrics"
            AppLanguage.ZH_TW -> "更換歌詞"
            AppLanguage.JA -> "歌詞を変更"
            AppLanguage.DE -> "Liedtext ändern"
            AppLanguage.ES -> "Cambiar letra"
            AppLanguage.FR -> "Changer les paroles"
            AppLanguage.ID -> "Ubah lirik"
            AppLanguage.IT -> "Cambia testo"
            AppLanguage.PL -> "Zmień tekst"
            AppLanguage.PT -> "Alterar letra"
            AppLanguage.KO -> "가사 변경"
        }

    val flagMenuFixSync: String
        get() = when (language) {
            AppLanguage.RU -> "Исправить синхронизацию"
            AppLanguage.EN -> "Fix synchronization"
            AppLanguage.ZH_TW -> "修正時間軸同步"
            AppLanguage.JA -> "同期タイミングを修正"
            AppLanguage.DE -> "Synchronisation korrigieren"
            AppLanguage.ES -> "Corregir sincronización"
            AppLanguage.FR -> "Corriger la synchronisation"
            AppLanguage.ID -> "Perbaiki sinkronisasi"
            AppLanguage.IT -> "Correggi sincronizzazione"
            AppLanguage.PL -> "Popraw synchronizację"
            AppLanguage.PT -> "Corrigir sincronização"
            AppLanguage.KO -> "동기화 수정"
        }

    val flagMenuSyncManually: String
        get() = when (language) {
            AppLanguage.RU -> "Синхронизировать вручную"
            AppLanguage.EN -> "Synchronize manually"
            AppLanguage.ZH_TW -> "手動同步時間軸"
            AppLanguage.JA -> "手動で同期する"
            AppLanguage.DE -> "Manuell synchronisieren"
            AppLanguage.ES -> "Sincronizar manualmente"
            AppLanguage.FR -> "Synchroniser manuellement"
            AppLanguage.ID -> "Sinkronkan secara manual"
            AppLanguage.IT -> "Sincronizza manualmente"
            AppLanguage.PL -> "Synchronizuj ręcznie"
            AppLanguage.PT -> "Sincronizar manualmente"
            AppLanguage.KO -> "수동으로 동기화"
        }

    val flagMenuResetManualSync: String
        get() = when (language) {
            AppLanguage.RU -> "Сбросить ручную синхронизацию"
            AppLanguage.EN -> "Reset manual sync"
            AppLanguage.ZH_TW -> "重設手動同步"
            AppLanguage.JA -> "手動同期をリセット"
            AppLanguage.DE -> "Manuelle Synchronisation zurücksetzen"
            AppLanguage.ES -> "Restablecer sincronización manual"
            AppLanguage.FR -> "Réinitialiser la synchro manuelle"
            AppLanguage.ID -> "Atur ulang sinkronisasi manual"
            AppLanguage.IT -> "Ripristina sincronizzazione manuale"
            AppLanguage.PL -> "Resetuj ręczną synchronizację"
            AppLanguage.PT -> "Redefinir sincronização manual"
            AppLanguage.KO -> "수동 동기화 초기화"
        }

    val manualSyncSourceName: String
        get() = when (language) {
            AppLanguage.RU -> "Ручная синхронизация"
            AppLanguage.EN -> "Manual sync"
            AppLanguage.ZH_TW -> "手動同步"
            AppLanguage.JA -> "手動同期"
            AppLanguage.DE -> "Manuelle Synchronisation"
            AppLanguage.ES -> "Sincronización manual"
            AppLanguage.FR -> "Synchro manuelle"
            AppLanguage.ID -> "Sinkronisasi manual"
            AppLanguage.IT -> "Sincronizzazione manuale"
            AppLanguage.PL -> "Ręczna synchronizacja"
            AppLanguage.PT -> "Sincronização manual"
            AppLanguage.KO -> "수동 동기화"
        }

    val syncEditorTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Синхронизация текста"
            AppLanguage.EN -> "Lyrics Sync Editor"
            AppLanguage.ZH_TW -> "歌詞同步編輯器"
            AppLanguage.JA -> "歌詞同期エディタ"
            AppLanguage.DE -> "Liedtext-Synchronisation"
            AppLanguage.ES -> "Editor de sincronización"
            AppLanguage.FR -> "Éditeur de synchronisation"
            AppLanguage.ID -> "Editor Sinkronisasi Lirik"
            AppLanguage.IT -> "Editor sincronizzazione"
            AppLanguage.PL -> "Edytor synchronizacji"
            AppLanguage.PT -> "Editor de sincronização"
            AppLanguage.KO -> "가사 동기화 편집기"
        }

    val syncModeMarkupTab: String
        get() = when (language) {
            AppLanguage.RU -> "Разметка"
            AppLanguage.EN -> "Tap Markup"
            AppLanguage.ZH_TW -> "打點標記"
            AppLanguage.JA -> "タップ記録"
            AppLanguage.DE -> "Takt-Markierung"
            AppLanguage.ES -> "Marcado en vivo"
            AppLanguage.FR -> "Marquage au fil"
            AppLanguage.ID -> "Penandaan Ketuk"
            AppLanguage.IT -> "Marcatura a tempo"
            AppLanguage.PL -> "Rozmieszczanie"
            AppLanguage.PT -> "Marcação"
            AppLanguage.KO -> "탭 마크업"
        }

    val syncModeReviewTab: String
        get() = when (language) {
            AppLanguage.RU -> "Проверка и правка"
            AppLanguage.EN -> "Review & Edit"
            AppLanguage.ZH_TW -> "檢查與微調"
            AppLanguage.JA -> "確認と微調整"
            AppLanguage.DE -> "Prüfen & Bearbeiten"
            AppLanguage.ES -> "Revisión y ajuste"
            AppLanguage.FR -> "Vérifier et ajuster"
            AppLanguage.ID -> "Tinjau & Edit"
            AppLanguage.IT -> "Verifica e modifica"
            AppLanguage.PL -> "Sprawdź i popraw"
            AppLanguage.PT -> "Revisão e ajuste"
            AppLanguage.KO -> "검토 및 편집"
        }

    val syncExitUnsavedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Несохранённые изменения"
            AppLanguage.EN -> "Unsaved changes"
            AppLanguage.ZH_TW -> "未儲存的變更"
            AppLanguage.JA -> "未保存の変更"
            AppLanguage.DE -> "Ungespeicherte Änderungen"
            AppLanguage.ES -> "Cambios sin guardar"
            AppLanguage.FR -> "Modifications non enregistrées"
            AppLanguage.ID -> "Perubahan belum disimpan"
            AppLanguage.IT -> "Modifiche non salvate"
            AppLanguage.PL -> "Niezapisane zmiany"
            AppLanguage.PT -> "Alterações não salvas"
            AppLanguage.KO -> "저장되지 않은 변경사항"
        }

    val syncExitUnsavedMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Вы изменили метки синхронизации текста. Сохранить изменения перед выходом?"
            AppLanguage.EN -> "You modified the lyrics timestamps. Would you like to save before exiting?"
            AppLanguage.ZH_TW -> "您已修改歌詞時間軸。離開前是否要儲存變更？"
            AppLanguage.JA -> "歌詞のタイムスタンプが変更されています。終了前に保存しますか？"
            AppLanguage.DE -> "Sie haben die Zeitstempel geändert. Möchten Sie vor dem Beenden speichern?"
            AppLanguage.ES -> "Has modificado las marcas de tiempo. ¿Quieres guardar los cambios antes de salir?"
            AppLanguage.FR -> "Vous avez modifié la synchronisation. Enregistrer avant de quitter ?"
            AppLanguage.ID -> "Anda telah mengubah waktu lirik. Simpan perubahan sebelum keluar?"
            AppLanguage.IT -> "Hai modificato i tempi del testo. Vuoi salvare prima di uscire?"
            AppLanguage.PL -> "Zmieniono znaczniki czasu tekstu. Zapisać zmiany przed wyjściem?"
            AppLanguage.PT -> "Você alterou os tempos da letra. Deseja salvar antes de sair?"
            AppLanguage.KO -> "가사 타임스탬프를 수정했습니다. 종료하기 전에 저장할까요?"
        }

    val syncExitSaveAction: String
        get() = when (language) {
            AppLanguage.RU -> "Сохранить"
            AppLanguage.EN -> "Save"
            AppLanguage.ZH_TW -> "儲存"
            AppLanguage.JA -> "保存"
            AppLanguage.DE -> "Speichern"
            AppLanguage.ES -> "Guardar"
            AppLanguage.FR -> "Enregistrer"
            AppLanguage.ID -> "Simpan"
            AppLanguage.IT -> "Salva"
            AppLanguage.PL -> "Zapisz"
            AppLanguage.PT -> "Salvar"
            AppLanguage.KO -> "저장"
        }

    val syncExitDiscardAction: String
        get() = when (language) {
            AppLanguage.RU -> "Отбросить"
            AppLanguage.EN -> "Discard"
            AppLanguage.ZH_TW -> "捨棄"
            AppLanguage.JA -> "破棄"
            AppLanguage.DE -> "Verwerfen"
            AppLanguage.ES -> "Descartar"
            AppLanguage.FR -> "Ignorer"
            AppLanguage.ID -> "Buang"
            AppLanguage.IT -> "Scarta"
            AppLanguage.PL -> "Odrzuć"
            AppLanguage.PT -> "Descartar"
            AppLanguage.KO -> "버리기"
        }

    val syncExitContinueAction: String
        get() = when (language) {
            AppLanguage.RU -> "Продолжить"
            AppLanguage.EN -> "Continue"
            AppLanguage.ZH_TW -> "繼續編輯"
            AppLanguage.JA -> "続ける"
            AppLanguage.DE -> "Fortfahren"
            AppLanguage.ES -> "Continuar"
            AppLanguage.FR -> "Continuer"
            AppLanguage.ID -> "Lanjutkan"
            AppLanguage.IT -> "Continua"
            AppLanguage.PL -> "Kontynuuj"
            AppLanguage.PT -> "Continuar"
            AppLanguage.KO -> "계속하기"
        }

    val syncTapStartLineButtonLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Нажмите — начало строки"
            AppLanguage.EN -> "Tap — line start"
            AppLanguage.ZH_TW -> "點擊 — 此行開始"
            AppLanguage.JA -> "タップ — 行の開始"
            AppLanguage.DE -> "Tippen — Zeilenbeginn"
            AppLanguage.ES -> "Toca — inicio de línea"
            AppLanguage.FR -> "Appuyer — début de ligne"
            AppLanguage.ID -> "Ketuk — awal baris"
            AppLanguage.IT -> "Tocca — inizio riga"
            AppLanguage.PL -> "Dotknij — początek linii"
            AppLanguage.PT -> "Toque — início da linha"
            AppLanguage.KO -> "탭 — 가사 줄 시작"
        }

    val syncTapEndLineButtonLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Нажмите — конец строки"
            AppLanguage.EN -> "Tap — line end"
            AppLanguage.ZH_TW -> "點擊 — 此行結束"
            AppLanguage.JA -> "タップ — 行の終了"
            AppLanguage.DE -> "Tippen — Zeilenende"
            AppLanguage.ES -> "Toca — fin de línea"
            AppLanguage.FR -> "Appuyer — fin de ligne"
            AppLanguage.ID -> "Ketuk — akhir baris"
            AppLanguage.IT -> "Tocca — fine riga"
            AppLanguage.PL -> "Dotknij — koniec linii"
            AppLanguage.PT -> "Toque — fim da linha"
            AppLanguage.KO -> "탭 — 가사 줄 끝"
        }

    val syncUndoStampButton: String
        get() = when (language) {
            AppLanguage.RU -> "Отменить метку"
            AppLanguage.EN -> "Undo stamp"
            AppLanguage.ZH_TW -> "復原標記"
            AppLanguage.JA -> "マークを戻す"
            AppLanguage.DE -> "Marke rückgängig"
            AppLanguage.ES -> "Deshacer marca"
            AppLanguage.FR -> "Annuler marque"
            AppLanguage.ID -> "Urungkan tanda"
            AppLanguage.IT -> "Annulla marca"
            AppLanguage.PL -> "Cofnij znacznik"
            AppLanguage.PT -> "Desfazer marca"
            AppLanguage.KO -> "마크 실행 취소"
        }

    val syncSeekBack5s: String
        get() = when (language) {
            AppLanguage.RU -> "−5 с"
            AppLanguage.EN -> "−5 s"
            AppLanguage.ZH_TW -> "−5 秒"
            AppLanguage.JA -> "−5秒"
            AppLanguage.DE -> "−5 s"
            AppLanguage.ES -> "−5 s"
            AppLanguage.FR -> "−5 s"
            AppLanguage.ID -> "−5 dtk"
            AppLanguage.IT -> "−5 s"
            AppLanguage.PL -> "−5 s"
            AppLanguage.PT -> "−5 s"
            AppLanguage.KO -> "−5초"
        }

    val syncSeekForward5s: String
        get() = when (language) {
            AppLanguage.RU -> "+5 с"
            AppLanguage.EN -> "+5 s"
            AppLanguage.ZH_TW -> "+5 秒"
            AppLanguage.JA -> "+5秒"
            AppLanguage.DE -> "+5 s"
            AppLanguage.ES -> "+5 s"
            AppLanguage.FR -> "+5 s"
            AppLanguage.ID -> "+5 dtk"
            AppLanguage.IT -> "+5 s"
            AppLanguage.PL -> "+5 s"
            AppLanguage.PT -> "+5 s"
            AppLanguage.KO -> "+5초"
        }

    val syncDoneToReviewButton: String
        get() = when (language) {
            AppLanguage.RU -> "Готово"
            AppLanguage.EN -> "Done"
            AppLanguage.ZH_TW -> "完成"
            AppLanguage.JA -> "完了"
            AppLanguage.DE -> "Fertig"
            AppLanguage.ES -> "Listo"
            AppLanguage.FR -> "Terminé"
            AppLanguage.ID -> "Selesai"
            AppLanguage.IT -> "Fine"
            AppLanguage.PL -> "Gotowe"
            AppLanguage.PT -> "Concluído"
            AppLanguage.KO -> "완료"
        }

    val syncSettingsButton: String
        get() = when (language) {
            AppLanguage.RU -> "Настройки разметки"
            AppLanguage.EN -> "Markup settings"
            AppLanguage.ZH_TW -> "標記設定"
            AppLanguage.JA -> "記録設定"
            AppLanguage.DE -> "Markierungs-Einstellungen"
            AppLanguage.ES -> "Ajustes de marcado"
            AppLanguage.FR -> "Paramètres de marquage"
            AppLanguage.ID -> "Pengaturan penandaan"
            AppLanguage.IT -> "Impostazioni marcatura"
            AppLanguage.PL -> "Ustawienia rozmieszczania"
            AppLanguage.PT -> "Configurações de marcação"
            AppLanguage.KO -> "마크업 설정"
        }

    val syncReactionCompensationLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Компенсация реакции"
            AppLanguage.EN -> "Reaction compensation"
            AppLanguage.ZH_TW -> "反應延遲補償"
            AppLanguage.JA -> "反応遅延の補正"
            AppLanguage.DE -> "Reaktionsausgleich"
            AppLanguage.ES -> "Compensación de reacción"
            AppLanguage.FR -> "Compensation de réaction"
            AppLanguage.ID -> "Kompensasi reaksi"
            AppLanguage.IT -> "Compensazione reazione"
            AppLanguage.PL -> "Kompensacja reakcji"
            AppLanguage.PT -> "Compensação de reação"
            AppLanguage.KO -> "반응 지연 보정"
        }

    fun formatReactionCompensationMs(ms: Long): String = when (language) {
        AppLanguage.RU -> "$ms мс"
        else -> "$ms ms"
    }

    val syncVolumeDownAsTapLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Кнопка громкости «Вниз» как TAP"
            AppLanguage.EN -> "Volume Down key as TAP"
            AppLanguage.ZH_TW -> "使用「音量降低鍵」作為 TAP"
            AppLanguage.JA -> "音量ダウンキーをTAPとして使用"
            AppLanguage.DE -> "Leiser-Taste als TAP verwenden"
            AppLanguage.ES -> "Botón bajar volumen como TAP"
            AppLanguage.FR -> "Bouton Volume bas comme TAP"
            AppLanguage.ID -> "Tombol Volume Turun sebagai TAP"
            AppLanguage.IT -> "Tasto Volume Giù come TAP"
            AppLanguage.PL -> "Klawisz ściszania jako TAP"
            AppLanguage.PT -> "Botão Volume menos como TAP"
            AppLanguage.KO -> "볼륨 작게 버튼을 TAP으로 사용"
        }

    val syncGlobalOffsetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Общий сдвиг всего текста"
            AppLanguage.EN -> "Global offset (all lines)"
            AppLanguage.ZH_TW -> "全曲時間軸整體偏移"
            AppLanguage.JA -> "全体のタイミング調整"
            AppLanguage.DE -> "Gesamtversatz aller Zeilen"
            AppLanguage.ES -> "Desplazamiento global"
            AppLanguage.FR -> "Décalage global des paroles"
            AppLanguage.ID -> "Pergeseran waktu global"
            AppLanguage.IT -> "Scostamento globale testo"
            AppLanguage.PL -> "Przesunięcie całego tekstu"
            AppLanguage.PT -> "Deslocamento global"
            AppLanguage.KO -> "전체 가사 싱크 오프셋"
        }

    fun formatOffsetSeconds(sec: Float): String {
        val sign = if (sec > 0.001f) "+" else if (sec < -0.001f) "−" else ""
        val absVal = String.format(java.util.Locale.ROOT, "%.2f", kotlin.math.abs(sec))
        return when (language) {
            AppLanguage.RU -> "$sign$absVal с"
            AppLanguage.ZH_TW -> "$sign$absVal 秒"
            AppLanguage.JA -> "$sign${absVal}秒"
            AppLanguage.ID -> "$sign$absVal dtk"
            AppLanguage.KO -> "$sign${absVal}초"
            else -> "$sign$absVal s"
        }
    }

    fun formatPauseIndicatorLabel(seconds: Float): String {
        val formatted = if (language == AppLanguage.RU || language == AppLanguage.DE ||
            language == AppLanguage.ES || language == AppLanguage.FR ||
            language == AppLanguage.IT || language == AppLanguage.PL || language == AppLanguage.PT
        ) {
            String.format(java.util.Locale.ROOT, "%.1f", seconds).replace('.', ',')
        } else {
            String.format(java.util.Locale.ROOT, "%.1f", seconds)
        }
        return when (language) {
            AppLanguage.RU -> "♪ пауза $formatted с"
            AppLanguage.EN -> "♪ pause $formatted s"
            AppLanguage.ZH_TW -> "♪ 間奏 $formatted 秒"
            AppLanguage.JA -> "♪ 間奏 ${formatted}秒"
            AppLanguage.DE -> "♪ Pause $formatted s"
            AppLanguage.ES -> "♪ pausa $formatted s"
            AppLanguage.FR -> "♪ pause $formatted s"
            AppLanguage.ID -> "♪ jeda $formatted dtk"
            AppLanguage.IT -> "♪ pausa $formatted s"
            AppLanguage.PL -> "♪ pauza $formatted s"
            AppLanguage.PT -> "♪ pausa $formatted s"
            AppLanguage.KO -> "♪ 간주 ${formatted}초"
        }
    }

    val linesPlurals: PluralForms
        get() = when (language) {
            AppLanguage.RU -> PluralForms(one = "%d строка", few = "%d строки", many = "%d строк", other = "%d строк")
            AppLanguage.EN -> PluralForms(one = "%d line", other = "%d lines")
            AppLanguage.ZH_TW -> PluralForms(other = "%d 行")
            AppLanguage.JA -> PluralForms(other = "%d 行")
            AppLanguage.DE -> PluralForms(one = "%d Zeile", other = "%d Zeilen")
            AppLanguage.ES -> PluralForms(one = "%d línea", other = "%d líneas")
            AppLanguage.FR -> PluralForms(one = "%d ligne", other = "%d lignes")
            AppLanguage.ID -> PluralForms(other = "%d baris")
            AppLanguage.IT -> PluralForms(one = "%d riga", other = "%d righe")
            AppLanguage.PL -> PluralForms(one = "%d linia", few = "%d linie", many = "%d linii", other = "%d linii")
            AppLanguage.PT -> PluralForms(one = "%d linha", other = "%d linhas")
            AppLanguage.KO -> PluralForms(other = "%d줄")
        }

    fun formatLinesCount(count: Int): String = linesPlurals.format(language, count)

    val syncInsertPauseAfterLine: String
        get() = when (language) {
            AppLanguage.RU -> "Вставить паузу после строки"
            AppLanguage.EN -> "Insert pause after line"
            AppLanguage.ZH_TW -> "在此行後插入間奏"
            AppLanguage.JA -> "行の後に間奏を挿入"
            AppLanguage.DE -> "Pause nach Zeile einfügen"
            AppLanguage.ES -> "Insertar pausa tras la línea"
            AppLanguage.FR -> "Insérer une pause après la ligne"
            AppLanguage.ID -> "Sisipkan jeda setelah baris"
            AppLanguage.IT -> "Inserisci pausa dopo la riga"
            AppLanguage.PL -> "Wstaw pauzę po linii"
            AppLanguage.PT -> "Inserir pausa após a linha"
            AppLanguage.KO -> "이 줄 뒤에 간주 삽입"
        }

    val syncEditLineTextAction: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить текст строки"
            AppLanguage.EN -> "Edit line text"
            AppLanguage.ZH_TW -> "編輯歌詞文字"
            AppLanguage.JA -> "行のテキストを編集"
            AppLanguage.DE -> "Zeilentext bearbeiten"
            AppLanguage.ES -> "Editar texto de la línea"
            AppLanguage.FR -> "Modifier le texte de la ligne"
            AppLanguage.ID -> "Edit teks baris"
            AppLanguage.IT -> "Modifica testo riga"
            AppLanguage.PL -> "Edytuj tekst linii"
            AppLanguage.PT -> "Editar texto da linha"
            AppLanguage.KO -> "가사 줄 텍스트 편집"
        }

    val syncDeleteLineAction: String
        get() = when (language) {
            AppLanguage.RU -> "Удалить строку"
            AppLanguage.EN -> "Delete line"
            AppLanguage.ZH_TW -> "刪除此行"
            AppLanguage.JA -> "行を削除"
            AppLanguage.DE -> "Zeile löschen"
            AppLanguage.ES -> "Eliminar línea"
            AppLanguage.FR -> "Supprimer la ligne"
            AppLanguage.ID -> "Hapus baris"
            AppLanguage.IT -> "Elimina riga"
            AppLanguage.PL -> "Usuń linię"
            AppLanguage.PT -> "Excluir linha"
            AppLanguage.KO -> "줄 삭제"
        }

    val syncAddLineAction: String
        get() = when (language) {
            AppLanguage.RU -> "Добавить строку"
            AppLanguage.EN -> "Add line"
            AppLanguage.ZH_TW -> "新增歌詞行"
            AppLanguage.JA -> "行を追加"
            AppLanguage.DE -> "Zeile hinzufügen"
            AppLanguage.ES -> "Añadir línea"
            AppLanguage.FR -> "Ajouter une ligne"
            AppLanguage.ID -> "Tambah baris"
            AppLanguage.IT -> "Aggiungi riga"
            AppLanguage.PL -> "Dodaj linię"
            AppLanguage.PT -> "Adicionar linha"
            AppLanguage.KO -> "줄 추가"
        }

    val syncResyncFromHereAction: String
        get() = when (language) {
            AppLanguage.RU -> "Пересинхронизировать с этой строки"
            AppLanguage.EN -> "Resync from this line"
            AppLanguage.ZH_TW -> "從此行開始重新打點"
            AppLanguage.JA -> "この行から再同期する"
            AppLanguage.DE -> "Ab dieser Zeile neu synchronisieren"
            AppLanguage.ES -> "Resincronizar desde esta línea"
            AppLanguage.FR -> "Resynchroniser à partir d'ici"
            AppLanguage.ID -> "Sinkronkan ulang dari baris ini"
            AppLanguage.IT -> "Risincronizza da questa riga"
            AppLanguage.PL -> "Zsynchronizuj ponownie od tej linii"
            AppLanguage.PT -> "Ressincronizar a partir desta linha"
            AppLanguage.KO -> "이 줄부터 다시 동기화"
        }

    val syncManualTimeInputTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Время строки (мм:сс.сс)"
            AppLanguage.EN -> "Line timestamp (mm:ss.xx)"
            AppLanguage.ZH_TW -> "行時間戳 (mm:ss.xx)"
            AppLanguage.JA -> "タイムスタンプ (mm:ss.xx)"
            AppLanguage.DE -> "Zeitstempel (mm:ss.xx)"
            AppLanguage.ES -> "Tiempo de línea (mm:ss.xx)"
            AppLanguage.FR -> "Horodatage (mm:ss.xx)"
            AppLanguage.ID -> "Waktu baris (mm:ss.xx)"
            AppLanguage.IT -> "Tempo riga (mm:ss.xx)"
            AppLanguage.PL -> "Czas linii (mm:ss.xx)"
            AppLanguage.PT -> "Tempo da linha (mm:ss.xx)"
            AppLanguage.KO -> "줄 시간 (mm:ss.xx)"
        }

    val syncEditPauseTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Настройка паузы (проигрыша)"
            AppLanguage.EN -> "Edit instrumental pause"
            AppLanguage.ZH_TW -> "調整間奏區間"
            AppLanguage.JA -> "間奏区間の編集"
            AppLanguage.DE -> "Instrumentalpause bearbeiten"
            AppLanguage.ES -> "Editar pausa instrumental"
            AppLanguage.FR -> "Modifier la pause instrumentale"
            AppLanguage.ID -> "Edit jeda instrumental"
            AppLanguage.IT -> "Modifica pausa strumentale"
            AppLanguage.PL -> "Edytuj pauzę instrumentalną"
            AppLanguage.PT -> "Editar pausa instrumental"
            AppLanguage.KO -> "간주 구간 편집"
        }

    val syncPauseStartLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Начало паузы (конец строки)"
            AppLanguage.EN -> "Pause start (line end)"
            AppLanguage.ZH_TW -> "間奏開始（上行結束）"
            AppLanguage.JA -> "間奏の開始（行の終了）"
            AppLanguage.DE -> "Pausenbeginn (Zeilenende)"
            AppLanguage.ES -> "Inicio de pausa (fin de línea)"
            AppLanguage.FR -> "Début de pause (fin de ligne)"
            AppLanguage.ID -> "Awal jeda (akhir baris)"
            AppLanguage.IT -> "Inizio pausa (fine riga)"
            AppLanguage.PL -> "Początek pauzy (koniec linii)"
            AppLanguage.PT -> "Início da pausa (fim da linha)"
            AppLanguage.KO -> "간주 시작 (이전 줄 끝)"
        }

    val syncPauseEndLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Конец паузы (начало следующей)"
            AppLanguage.EN -> "Pause end (next line start)"
            AppLanguage.ZH_TW -> "間奏結束（下行開始）"
            AppLanguage.JA -> "間奏の終了（次の行の開始）"
            AppLanguage.DE -> "Pausenende (nächster Zeilenbeginn)"
            AppLanguage.ES -> "Fin de pausa (inicio siguiente)"
            AppLanguage.FR -> "Fin de pause (début suivant)"
            AppLanguage.ID -> "Akhir jeda (awal baris berikutnya)"
            AppLanguage.IT -> "Fine pausa (inizio successiva)"
            AppLanguage.PL -> "Koniec pauzy (początek następnej)"
            AppLanguage.PT -> "Fim da pausa (início da próxima)"
            AppLanguage.KO -> "간주 끝 (다음 줄 시작)"
        }

    val syncWordTimingDroppedNotice: String
        get() = when (language) {
            AppLanguage.RU -> "Пословная разметка этой строки сброшена при ручной правке времени"
            AppLanguage.EN -> "Word-by-word timing for this line was cleared due to manual timestamp edit"
            AppLanguage.ZH_TW -> "手動調整單行時間後，已移除該行的逐字時間軸"
            AppLanguage.JA -> "手動調整により、この行の単語ごとの同期データは解除されました"
            AppLanguage.DE -> "Wort-für-Wort-Timing dieser Zeile wurde durch manuelle Bearbeitung zurückgesetzt"
            AppLanguage.ES -> "La sincronización palabra por palabra de esta línea se descartó al ajustar manualmente"
            AppLanguage.FR -> "La synchro mot à mot de cette ligne a été effacée suite à l'ajustement manuel"
            AppLanguage.ID -> "Sinkronisasi per kata untuk baris ini dihapus karena pengeditan manual"
            AppLanguage.IT -> "La sincronizzazione parola per parola di questa riga è stata rimossa"
            AppLanguage.PL -> "Synchronizacja słowo po słowie dla tej linii została usunięta po ręcznej korekcie"
            AppLanguage.PT -> "A sincronização palavra por palavra desta linha foi descartada ao ajustar manualmente"
            AppLanguage.KO -> "수동 시간 조정으로 인해 이 줄의 단어별 싱크가 해제되었습니다"
        }

    val syncValidationAutoFixedToast: String
        get() = when (language) {
            AppLanguage.RU -> "Нарушен порядок времени строк — автоматически скорректировано (+10 мс)"
            AppLanguage.EN -> "Out-of-order line timestamps were automatically adjusted (+10 ms)"
            AppLanguage.ZH_TW -> "時間軸順序重疊，已自動微調修正 (+10 ms)"
            AppLanguage.JA -> "タイムスタンプの順序を自動補正しました (+10 ms)"
            AppLanguage.DE -> "Zeitstempel-Reihenfolge wurde automatisch korrigiert (+10 ms)"
            AppLanguage.ES -> "Se corrigió automáticamente el orden de tiempos (+10 ms)"
            AppLanguage.FR -> "Ordre des horodatages ajusté automatiquement (+10 ms)"
            AppLanguage.ID -> "Urutan waktu baris disesuaikan secara otomatis (+10 ms)"
            AppLanguage.IT -> "Ordine dei tempi corretto automaticamente (+10 ms)"
            AppLanguage.PL -> "Automatycznie skorygowano kolejność znaczników czasu (+10 ms)"
            AppLanguage.PT -> "A ordem dos tempos foi ajustada automaticamente (+10 ms)"
            AppLanguage.KO -> "시간 순서가 어긋난 줄이 자동 보정되었습니다 (+10 ms)"
        }

    val syncDuplicateTimeBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Одинаковое время"
            AppLanguage.EN -> "Duplicate timestamp"
            AppLanguage.ZH_TW -> "時間戳重複"
            AppLanguage.JA -> "同一タイムスタンプ"
            AppLanguage.DE -> "Gleiche Zeit"
            AppLanguage.ES -> "Tiempo duplicado"
            AppLanguage.FR -> "Temps identique"
            AppLanguage.ID -> "Waktu duplikat"
            AppLanguage.IT -> "Tempo duplicato"
            AppLanguage.PL -> "Ten sam czas"
            AppLanguage.PT -> "Tempo duplicado"
            AppLanguage.KO -> "중복된 시간"
        }

    val syncAfterTrackEndWarning: String
        get() = when (language) {
            AppLanguage.RU -> "После конца трека"
            AppLanguage.EN -> "Past track end"
            AppLanguage.ZH_TW -> "超出歌曲結尾"
            AppLanguage.JA -> "曲の長さを超過"
            AppLanguage.DE -> "Nach Titelende"
            AppLanguage.ES -> "Después del final"
            AppLanguage.FR -> "Après la fin du titre"
            AppLanguage.ID -> "Melewati akhir lagu"
            AppLanguage.IT -> "Oltre fine traccia"
            AppLanguage.PL -> "Po końcu utworu"
            AppLanguage.PT -> "Após o fim da faixa"
            AppLanguage.KO -> "곡 길이 초과"
        }

    val syncSavedSuccessToast: String
        get() = when (language) {
            AppLanguage.RU -> "Ручная синхронизация сохранена и закреплена"
            AppLanguage.EN -> "Manual synchronization saved and pinned"
            AppLanguage.ZH_TW -> "手動同步已儲存並釘選"
            AppLanguage.JA -> "手動同期を保存して固定しました"
            AppLanguage.DE -> "Manuelle Synchronisation gespeichert und angeheftet"
            AppLanguage.ES -> "Sincronización manual guardada y fijada"
            AppLanguage.FR -> "Synchronisation manuelle enregistrée et épinglée"
            AppLanguage.ID -> "Sinkronisasi manual disimpan dan disematkan"
            AppLanguage.IT -> "Sincronizzazione manuale salvata e fissata"
            AppLanguage.PL -> "Ręczna synchronizacja zapisana i przypięta"
            AppLanguage.PT -> "Sincronização manual salva e fixada"
            AppLanguage.KO -> "수동 동기화가 저장 및 고정되었습니다"
        }

    val listenTogetherShort: String get() = listenTogether
    val shuffleAll: String get() = shuffleMusic
    val playlistsTab: String
        get() = when (language) {
            AppLanguage.RU -> "Плейлисты"
            AppLanguage.EN -> "Playlists"
            AppLanguage.ZH_TW -> "播放清單"
            AppLanguage.JA -> "プレイリスト"
            AppLanguage.DE -> "Playlists"
            AppLanguage.ES -> "Listas"
            AppLanguage.FR -> "Playlists"
            AppLanguage.ID -> "Playlist"
            AppLanguage.IT -> "Playlist"
            AppLanguage.PL -> "Playlisty"
            AppLanguage.PT -> "Playlists"
            AppLanguage.KO -> "플레이리스트"
        }

    val albumsTab: String
        get() = when (language) {
            AppLanguage.RU -> "Альбомы"
            AppLanguage.EN -> "Albums"
            AppLanguage.ZH_TW -> "專輯"
            AppLanguage.JA -> "アルバム"
            AppLanguage.DE -> "Alben"
            AppLanguage.ES -> "Álbumes"
            AppLanguage.FR -> "Albums"
            AppLanguage.ID -> "Album"
            AppLanguage.IT -> "Album"
            AppLanguage.PL -> "Albumy"
            AppLanguage.PT -> "Álbuns"
            AppLanguage.KO -> "앨범"
        }

    val tracksTab: String
        get() = when (language) {
            AppLanguage.RU -> "Треки"
            AppLanguage.EN -> "Tracks"
            AppLanguage.ZH_TW -> "曲目"
            AppLanguage.JA -> "トラック"
            AppLanguage.DE -> "Titel"
            AppLanguage.ES -> "Pistas"
            AppLanguage.FR -> "Morceaux"
            AppLanguage.ID -> "Lagu"
            AppLanguage.IT -> "Brani"
            AppLanguage.PL -> "Utwory"
            AppLanguage.PT -> "Faixas"
            AppLanguage.KO -> "곡"
        }

    val artistsTab: String
        get() = when (language) {
            AppLanguage.RU -> "Исполнители"
            AppLanguage.EN -> "Artists"
            AppLanguage.ZH_TW -> "演出者"
            AppLanguage.JA -> "アーティスト"
            AppLanguage.DE -> "Künstler"
            AppLanguage.ES -> "Artistas"
            AppLanguage.FR -> "Artistes"
            AppLanguage.ID -> "Artis"
            AppLanguage.IT -> "Artisti"
            AppLanguage.PL -> "Wykonawcy"
            AppLanguage.PT -> "Artistas"
            AppLanguage.KO -> "아티스트"
        }

    val openStatisticsButton: String get() = statsTitle

    val catLanguage: String
        get() = when (language) {
            AppLanguage.RU -> "Язык интерфейса"
            AppLanguage.EN -> "Interface Language"
            AppLanguage.ZH_TW -> "介面語言"
            AppLanguage.JA -> "言語設定"
            AppLanguage.DE -> "Oberflächensprache"
            AppLanguage.ES -> "Idioma de la interfaz"
            AppLanguage.FR -> "Langue de l'interface"
            AppLanguage.ID -> "Bahasa Antarmuka"
            AppLanguage.IT -> "Lingua interfaccia"
            AppLanguage.PL -> "Język interfejsu"
            AppLanguage.PT -> "Idioma da interface"
            AppLanguage.KO -> "인터페이스 언어"
        }

    val catSorting: String
        get() = when (language) {
            AppLanguage.RU -> "Схема сортировки"
            AppLanguage.EN -> "Sort order"
            AppLanguage.ZH_TW -> "排序方式"
            AppLanguage.JA -> "並び替え順"
            AppLanguage.DE -> "Sortierschema"
            AppLanguage.ES -> "Esquema de ordenación"
            AppLanguage.FR -> "Ordre de tri"
            AppLanguage.ID -> "Skema Pengurutan"
            AppLanguage.IT -> "Schema di ordinamento"
            AppLanguage.PL -> "Schemat sortowania"
            AppLanguage.PT -> "Esquema de ordenação"
            AppLanguage.KO -> "정렬 방식"
        }

    val crossfadeLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Плавный переход (Crossfade)"
            AppLanguage.EN -> "Crossfade Transition"
            AppLanguage.ZH_TW -> "淡入淡出（Crossfade）"
            AppLanguage.JA -> "クロスフェード切替"
            AppLanguage.DE -> "Überblendung (Crossfade)"
            AppLanguage.ES -> "Transición Crossfade"
            AppLanguage.FR -> "Fondu enchaîné (Crossfade)"
            AppLanguage.ID -> "Transisi Crossfade"
            AppLanguage.IT -> "Dissolvenza incrociata"
            AppLanguage.PL -> "Płynne przejście (Crossfade)"
            AppLanguage.PT -> "Transição suave (Crossfade)"
            AppLanguage.KO -> "크로스페이드 전환"
        }

    val catLyricsData: String
        get() = when (language) {
            AppLanguage.RU -> "Тексты песен"
            AppLanguage.EN -> "Lyrics & Saved Data"
            AppLanguage.ZH_TW -> "歌詞與儲存資料"
            AppLanguage.JA -> "歌詞と保存データ"
            AppLanguage.DE -> "Liedtexte & Daten"
            AppLanguage.ES -> "Letras y datos"
            AppLanguage.FR -> "Paroles et données"
            AppLanguage.ID -> "Lirik & Data"
            AppLanguage.IT -> "Testi e dati"
            AppLanguage.PL -> "Teksty i dane"
            AppLanguage.PT -> "Letras e dados"
            AppLanguage.KO -> "가사 및 저장 데이터"
        }

    val catListenTogether: String get() = listenTogether
    val clearCacheButton: String get() = lyricsClearCacheButton

    val catInterface: String
        get() = when (language) {
            AppLanguage.RU -> "Режим открытия альбомов и плейлистов"
            AppLanguage.EN -> "Album & Playlist Open Mode"
            AppLanguage.ZH_TW -> "專輯與播放清單開啟模式"
            AppLanguage.JA -> "アルバムとプレイリストの表示形式"
            AppLanguage.DE -> "Öffnungsmodus für Alben"
            AppLanguage.ES -> "Modo de apertura de álbumes"
            AppLanguage.FR -> "Mode d'ouverture d'album"
            AppLanguage.ID -> "Mode Buka Album & Playlist"
            AppLanguage.IT -> "Modalità apertura album"
            AppLanguage.PL -> "Tryb otwierania albumów"
            AppLanguage.PT -> "Modo de abertura de álbuns"
            AppLanguage.KO -> "앨범 및 플레이리스트 열기 방식"
        }

    val minDurationLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Минимальная длительность трека"
            AppLanguage.EN -> "Minimum Track Duration"
            AppLanguage.ZH_TW -> "最短曲目時長"
            AppLanguage.JA -> "最小トラック長"
            AppLanguage.DE -> "Mindestdauer"
            AppLanguage.ES -> "Duración mínima"
            AppLanguage.FR -> "Durée minimale"
            AppLanguage.ID -> "Durasi Minimum"
            AppLanguage.IT -> "Durata minima"
            AppLanguage.PL -> "Minimalny czas trwania"
            AppLanguage.PT -> "Duração mínima"
            AppLanguage.KO -> "최소 곡 길이"
        }

    val musicFoldersLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Папки с музыкой"
            AppLanguage.EN -> "Music Folders"
            AppLanguage.ZH_TW -> "音樂資料夾"
            AppLanguage.JA -> "音楽フォルダ"
            AppLanguage.DE -> "Musikordner"
            AppLanguage.ES -> "Carpetas de música"
            AppLanguage.FR -> "Dossiers musicaux"
            AppLanguage.ID -> "Folder Musik"
            AppLanguage.IT -> "Cartelle musicali"
            AppLanguage.PL -> "Foldery z muzyką"
            AppLanguage.PT -> "Pastas de música"
            AppLanguage.KO -> "음악 폴더"
        }

    fun formatTracksCount(count: Int): String = tracksPlurals.format(language, count)
    fun formatPeersCount(count: Int): String = peersPlurals.format(language, count)

    fun formatMegabytes(mbFormatted: String): String = when (language) {
        AppLanguage.RU -> "$mbFormatted МБ"
        AppLanguage.FR -> "$mbFormatted Mo"
        else -> "$mbFormatted MB"
    }

    val chooseLanguageDialogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выберите язык"
            AppLanguage.EN -> "Choose Language"
            AppLanguage.ZH_TW -> "選擇語言"
            AppLanguage.JA -> "言語を選択"
            AppLanguage.DE -> "Sprache wählen"
            AppLanguage.ES -> "Seleccionar idioma"
            AppLanguage.FR -> "Choisir la langue"
            AppLanguage.ID -> "Pilih Bahasa"
            AppLanguage.IT -> "Scegli la lingua"
            AppLanguage.PL -> "Wybierz język"
            AppLanguage.PT -> "Escolher idioma"
            AppLanguage.KO -> "언어 선택"
        }

    val chooseLanguageDialogSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Системный язык определён автоматически. Вы можете изменить его сейчас или позже в настройках."
            AppLanguage.EN -> "System language was detected automatically. You can change it now or later in Settings."
            AppLanguage.ZH_TW -> "已自動偵測系統語言。您可以現在更改，或稍後在設定中調整。"
            AppLanguage.JA -> "システム言語が自動検出されました。今すぐ、または後で設定から変更できます。"
            AppLanguage.DE -> "Die Systemsprache wurde automatisch erkannt. Sie können sie jetzt oder später in den Einstellungen ändern."
            AppLanguage.ES -> "Se detectó el idioma del sistema automáticamente. Puedes cambiarlo ahora o más tarde en Ajustes."
            AppLanguage.FR -> "La langue du système a été détectée automatiquement. Vous pouvez la modifier maintenant ou plus tard dans les paramètres."
            AppLanguage.ID -> "Bahasa sistem terdeteksi secara otomatis. Anda dapat mengubahnya sekarang atau nanti di Pengaturan."
            AppLanguage.IT -> "La lingua di sistema è stata rilevata automaticamente. Puoi modificarla ora o più tardi nelle Impostazioni."
            AppLanguage.PL -> "Język systemu został wykryty automatycznie. Możesz go zmienić teraz lub później w Ustawieniach."
            AppLanguage.PT -> "O idioma do sistema foi detectado automaticamente. Você pode alterá-lo agora ou depois nas Configurações."
            AppLanguage.KO -> "시스템 언어가 자동으로 감지되었습니다. 지금 변경하거나 나중에 설정에서 변경할 수 있습니다."
        }

    val confirmAction: String
        get() = when (language) {
            AppLanguage.RU -> "Подтвердить"
            AppLanguage.EN -> "Confirm"
            AppLanguage.ZH_TW -> "確認"
            AppLanguage.JA -> "確認"
            AppLanguage.DE -> "Bestätigen"
            AppLanguage.ES -> "Confirmar"
            AppLanguage.FR -> "Confirmer"
            AppLanguage.ID -> "Konfirmasi"
            AppLanguage.IT -> "Conferma"
            AppLanguage.PL -> "Potwierdź"
            AppLanguage.PT -> "Confirmar"
            AppLanguage.KO -> "확인"
        }

    val closeAction: String
        get() = when (language) {
            AppLanguage.RU -> "Закрыть"
            AppLanguage.EN -> "Close"
            AppLanguage.ZH_TW -> "關閉"
            AppLanguage.JA -> "閉じる"
            AppLanguage.DE -> "Schließen"
            AppLanguage.ES -> "Cerrar"
            AppLanguage.FR -> "Fermer"
            AppLanguage.ID -> "Tutup"
            AppLanguage.IT -> "Chiudi"
            AppLanguage.PL -> "Zamknij"
            AppLanguage.PT -> "Fechar"
            AppLanguage.KO -> "닫기"
        }

    val backAction: String
        get() = when (language) {
            AppLanguage.RU -> "Назад"
            AppLanguage.EN -> "Back"
            AppLanguage.ZH_TW -> "返回"
            AppLanguage.JA -> "戻る"
            AppLanguage.DE -> "Zurück"
            AppLanguage.ES -> "Atrás"
            AppLanguage.FR -> "Retour"
            AppLanguage.ID -> "Kembali"
            AppLanguage.IT -> "Indietro"
            AppLanguage.PL -> "Wstecz"
            AppLanguage.PT -> "Voltar"
            AppLanguage.KO -> "뒤로"
        }

    val collapsePlayer: String
        get() = when (language) {
            AppLanguage.RU -> "Свернуть"
            AppLanguage.EN -> "Collapse"
            AppLanguage.ZH_TW -> "收合"
            AppLanguage.JA -> "折りたたむ"
            AppLanguage.DE -> "Minimieren"
            AppLanguage.ES -> "Minimizar"
            AppLanguage.FR -> "Réduire"
            AppLanguage.ID -> "Ciutkan"
            AppLanguage.IT -> "Comprimi"
            AppLanguage.PL -> "Zwiń"
            AppLanguage.PT -> "Recolher"
            AppLanguage.KO -> "접기"
        }

    val favoriteLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Избранное"
            AppLanguage.EN -> "Favorites"
            AppLanguage.ZH_TW -> "最愛"
            AppLanguage.JA -> "お気に入り"
            AppLanguage.DE -> "Favoriten"
            AppLanguage.ES -> "Favoritos"
            AppLanguage.FR -> "Favoris"
            AppLanguage.ID -> "Favorit"
            AppLanguage.IT -> "Preferiti"
            AppLanguage.PL -> "Ulubione"
            AppLanguage.PT -> "Favoritos"
            AppLanguage.KO -> "즐겨찾기"
        }

    val fontScaleLimitNotice: String
        get() = when (language) {
            AppLanguage.RU -> "Размер шрифта в приложении ограничен для корректного отображения"
            AppLanguage.EN -> "App font size is capped to ensure proper layout display"
            AppLanguage.ZH_TW -> "應用程式字體大小已限制，以確保介面正常顯示"
            AppLanguage.JA -> "表示崩れを防ぐため、アプリ内のフォントサイズ上限が制限されています"
            AppLanguage.DE -> "Die Schriftgröße der App ist für eine korrekte Darstellung begrenzt"
            AppLanguage.ES -> "El tamaño de fuente de la aplicación está limitado para una visualización correcta"
            AppLanguage.FR -> "La taille de police de l'application est limitée pour un affichage optimal"
            AppLanguage.ID -> "Ukuran font aplikasi dibatasi untuk tampilan tata letak yang tepat"
            AppLanguage.IT -> "La dimensione del carattere dell'app è limitata per una corretta visualizzazione"
            AppLanguage.PL -> "Rozmiar czcionki w aplikacji jest ograniczony w celu prawidłowego wyświetlania"
            AppLanguage.PT -> "O tamanho da fonte do aplicativo é limitado para exibição correta"
            AppLanguage.KO -> "올바른 화면 표시를 위해 앱 글꼴 크기가 제한됩니다"
        }

    val respectSystemFontScaleTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Учитывать системный размер шрифта"
            AppLanguage.EN -> "Respect system font size"
            AppLanguage.ZH_TW -> "套用系統字體大小"
            AppLanguage.JA -> "システムのフォントサイズを反映"
            AppLanguage.DE -> "Systemschriftgröße berücksichtigen"
            AppLanguage.ES -> "Respetar tamaño de fuente del sistema"
            AppLanguage.FR -> "Respecter la taille de police du système"
            AppLanguage.ID -> "Ikuti ukuran font sistem"
            AppLanguage.IT -> "Rispetta dimensione carattere di sistema"
            AppLanguage.PL -> "Uwzględniaj systemowy rozmiar czcionki"
            AppLanguage.PT -> "Respeitar tamanho da fonte do sistema"
            AppLanguage.KO -> "시스템 글꼴 크기 반영"
        }

    val respectSystemFontScaleSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Разрешить увеличение текста до 130% от стандартного размера"
            AppLanguage.EN -> "Allow text scaling up to 130% of the standard size"
            AppLanguage.ZH_TW -> "允許文字縮放至標準大小的 130%"
            AppLanguage.JA -> "標準サイズの最大130%までテキスト拡大を許可します"
            AppLanguage.DE -> "Textskalierung bis zu 130 % der Standardgröße erlauben"
            AppLanguage.ES -> "Permitir escalado de texto hasta el 130% del tamaño estándar"
            AppLanguage.FR -> "Autoriser l'agrandissement du texte jusqu'à 130 % de la taille standard"
            AppLanguage.ID -> "Izinkan penskalaan teks hingga 130% dari ukuran standar"
            AppLanguage.IT -> "Consenti ridimensionamento del testo fino al 130% della dimensione standard"
            AppLanguage.PL -> "Zezwalaj na powiększanie tekstu do 130% standardowego rozmiaru"
            AppLanguage.PT -> "Permitir ampliação do texto até 130% do tamanho padrão"
            AppLanguage.KO -> "표준 크기의 최대 130%까지 텍스트 확대 허용"
        }

    val previousTrack: String
        get() = when (language) {
            AppLanguage.RU -> "Предыдущий"
            AppLanguage.EN -> "Previous"
            AppLanguage.ZH_TW -> "上一首"
            AppLanguage.JA -> "前へ"
            AppLanguage.DE -> "Zurück"
            AppLanguage.ES -> "Anterior"
            AppLanguage.FR -> "Précédent"
            AppLanguage.ID -> "Sebelumnya"
            AppLanguage.IT -> "Precedente"
            AppLanguage.PL -> "Poprzedni"
            AppLanguage.PT -> "Anterior"
            AppLanguage.KO -> "이전"
        }

    val nextTrack: String
        get() = when (language) {
            AppLanguage.RU -> "Следующий"
            AppLanguage.EN -> "Next"
            AppLanguage.ZH_TW -> "下一首"
            AppLanguage.JA -> "次へ"
            AppLanguage.DE -> "Weiter"
            AppLanguage.ES -> "Siguiente"
            AppLanguage.FR -> "Suivant"
            AppLanguage.ID -> "Berikutnya"
            AppLanguage.IT -> "Successivo"
            AppLanguage.PL -> "Następny"
            AppLanguage.PT -> "Seguinte"
            AppLanguage.KO -> "다음"
        }

    val playLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Воспроизвести"
            AppLanguage.EN -> "Play"
            AppLanguage.ZH_TW -> "播放"
            AppLanguage.JA -> "再生"
            AppLanguage.DE -> "Wiedergabe"
            AppLanguage.ES -> "Reproducir"
            AppLanguage.FR -> "Lecture"
            AppLanguage.ID -> "Putar"
            AppLanguage.IT -> "Riproduci"
            AppLanguage.PL -> "Odtwórz"
            AppLanguage.PT -> "Reproduzir"
            AppLanguage.KO -> "재생"
        }

    val pauseLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Пауза"
            AppLanguage.EN -> "Pause"
            AppLanguage.ZH_TW -> "暫停"
            AppLanguage.JA -> "一時停止"
            AppLanguage.DE -> "Pause"
            AppLanguage.ES -> "Pausa"
            AppLanguage.FR -> "Pause"
            AppLanguage.ID -> "Jeda"
            AppLanguage.IT -> "Pausa"
            AppLanguage.PL -> "Pauza"
            AppLanguage.PT -> "Pausa"
            AppLanguage.KO -> "일시정지"
        }

    val repeatLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Повтор"
            AppLanguage.EN -> "Repeat"
            AppLanguage.ZH_TW -> "重複"
            AppLanguage.JA -> "リピート"
            AppLanguage.DE -> "Wiederholen"
            AppLanguage.ES -> "Repetir"
            AppLanguage.FR -> "Répéter"
            AppLanguage.ID -> "Ulangi"
            AppLanguage.IT -> "Ripeti"
            AppLanguage.PL -> "Powtarzaj"
            AppLanguage.PT -> "Repetir"
            AppLanguage.KO -> "반복"
        }

    val allFilterLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Все"
            AppLanguage.EN -> "All"
            AppLanguage.ZH_TW -> "全部"
            AppLanguage.JA -> "すべて"
            AppLanguage.DE -> "Alle"
            AppLanguage.ES -> "Todo"
            AppLanguage.FR -> "Tout"
            AppLanguage.ID -> "Semua"
            AppLanguage.IT -> "Tutti"
            AppLanguage.PL -> "Wszystkie"
            AppLanguage.PT -> "Todas"
            AppLanguage.KO -> "전체"
        }

    val sleepTimerShort: String
        get() = when (language) {
            AppLanguage.RU -> "Таймер"
            AppLanguage.EN -> "Timer"
            AppLanguage.ZH_TW -> "睡眠定時"
            AppLanguage.JA -> "タイマー"
            AppLanguage.DE -> "Timer"
            AppLanguage.ES -> "Temporizador"
            AppLanguage.FR -> "Minuteur"
            AppLanguage.ID -> "Timer"
            AppLanguage.IT -> "Timer"
            AppLanguage.PL -> "Timer"
            AppLanguage.PT -> "Timer"
            AppLanguage.KO -> "타이머"
        }

    val removeShort: String
        get() = when (language) {
            AppLanguage.RU -> "Убрать"
            AppLanguage.EN -> "Remove"
            AppLanguage.ZH_TW -> "移除"
            AppLanguage.JA -> "削除"
            AppLanguage.DE -> "Entfernen"
            AppLanguage.ES -> "Quitar"
            AppLanguage.FR -> "Retirer"
            AppLanguage.ID -> "Hapus"
            AppLanguage.IT -> "Rimuovi"
            AppLanguage.PL -> "Usuń"
            AppLanguage.PT -> "Remover"
            AppLanguage.KO -> "제거"
        }

    val unknownTrackTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Неизвестный трек"
            AppLanguage.EN -> "Unknown Track"
            AppLanguage.ZH_TW -> "未知曲目"
            AppLanguage.JA -> "不明な曲"
            AppLanguage.DE -> "Unbekannter Titel"
            AppLanguage.ES -> "Pista desconocida"
            AppLanguage.FR -> "Titre inconnu"
            AppLanguage.ID -> "Lagu Tidak Dikenal"
            AppLanguage.IT -> "Brano sconosciuto"
            AppLanguage.PL -> "Nieznany utwór"
            AppLanguage.PT -> "Faixa desconhecida"
            AppLanguage.KO -> "알 수 없는 곡"
        }

    val unknownArtistName: String
        get() = when (language) {
            AppLanguage.RU -> "Неизвестный исполнитель"
            AppLanguage.EN -> "Unknown Artist"
            AppLanguage.ZH_TW -> "未知演出者"
            AppLanguage.JA -> "不明なアーティスト"
            AppLanguage.DE -> "Unbekannter Künstler"
            AppLanguage.ES -> "Artista desconocido"
            AppLanguage.FR -> "Artiste inconnu"
            AppLanguage.ID -> "Artis Tidak Dikenal"
            AppLanguage.IT -> "Artista sconosciuto"
            AppLanguage.PL -> "Nieznany wykonawca"
            AppLanguage.PT -> "Artista desconhecido"
            AppLanguage.KO -> "알 수 없는 아티스트"
        }

    val unknownAlbumTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Неизвестный альбом"
            AppLanguage.EN -> "Unknown Album"
            AppLanguage.ZH_TW -> "未知專輯"
            AppLanguage.JA -> "不明なアルバム"
            AppLanguage.DE -> "Unbekanntes Album"
            AppLanguage.ES -> "Álbum desconocido"
            AppLanguage.FR -> "Album inconnu"
            AppLanguage.ID -> "Album Tidak Dikenal"
            AppLanguage.IT -> "Album sconosciuto"
            AppLanguage.PL -> "Nieznany album"
            AppLanguage.PT -> "Álbum desconhecido"
            AppLanguage.KO -> "알 수 없는 앨범"
        }

    val untitledPlaylistName: String
        get() = when (language) {
            AppLanguage.RU -> "Новый плейлист"
            AppLanguage.EN -> "New Playlist"
            AppLanguage.ZH_TW -> "新增播放清單"
            AppLanguage.JA -> "新しいプレイリスト"
            AppLanguage.DE -> "Neue Playlist"
            AppLanguage.ES -> "Nueva lista"
            AppLanguage.FR -> "Nouvelle playlist"
            AppLanguage.ID -> "Playlist Baru"
            AppLanguage.IT -> "Nuova playlist"
            AppLanguage.PL -> "Nowa playlista"
            AppLanguage.PT -> "Nova playlist"
            AppLanguage.KO -> "새 플레이리스트"
        }

    val singleTypeLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Сингл"
            AppLanguage.EN -> "Single"
            AppLanguage.ZH_TW -> "單曲"
            AppLanguage.JA -> "シングル"
            AppLanguage.DE -> "Single"
            AppLanguage.ES -> "Sencillo"
            AppLanguage.FR -> "Single"
            AppLanguage.ID -> "Single"
            AppLanguage.IT -> "Singolo"
            AppLanguage.PL -> "Singiel"
            AppLanguage.PT -> "Single"
            AppLanguage.KO -> "싱글"
        }

    val albumTypeLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Альбом"
            AppLanguage.EN -> "Album"
            AppLanguage.ZH_TW -> "專輯"
            AppLanguage.JA -> "アルバム"
            AppLanguage.DE -> "Album"
            AppLanguage.ES -> "Álbum"
            AppLanguage.FR -> "Album"
            AppLanguage.ID -> "Album"
            AppLanguage.IT -> "Album"
            AppLanguage.PL -> "Album"
            AppLanguage.PT -> "Álbum"
            AppLanguage.KO -> "앨범"
        }

    val internalMemoryFolder: String
        get() = when (language) {
            AppLanguage.RU -> "Внутренняя память"
            AppLanguage.EN -> "Internal Storage"
            AppLanguage.ZH_TW -> "內部儲存空間"
            AppLanguage.JA -> "内部ストレージ"
            AppLanguage.DE -> "Interner Speicher"
            AppLanguage.ES -> "Almacenamiento interno"
            AppLanguage.FR -> "Stockage interne"
            AppLanguage.ID -> "Penyimpanan Internal"
            AppLanguage.IT -> "Memoria interna"
            AppLanguage.PL -> "Pamięć wewnętrzna"
            AppLanguage.PT -> "Armazenamento interno"
            AppLanguage.KO -> "내장 메모리"
        }

    fun trackSortFieldLabel(field: TrackSortField): String = when (field) {
        TrackSortField.TITLE -> when (language) {
            AppLanguage.RU -> "По названию"
            AppLanguage.EN -> "By Title"
            AppLanguage.ZH_TW -> "依標題"
            AppLanguage.JA -> "曲名順"
            AppLanguage.DE -> "Nach Titel"
            AppLanguage.ES -> "Por título"
            AppLanguage.FR -> "Par titre"
            AppLanguage.ID -> "Menurut Judul"
            AppLanguage.IT -> "Per titolo"
            AppLanguage.PL -> "Według tytułu"
            AppLanguage.PT -> "Por título"
            AppLanguage.KO -> "제목순"
        }
        TrackSortField.ARTIST -> when (language) {
            AppLanguage.RU -> "По исполнителю"
            AppLanguage.EN -> "By Artist"
            AppLanguage.ZH_TW -> "依演出者"
            AppLanguage.JA -> "アーティスト順"
            AppLanguage.DE -> "Nach Künstler"
            AppLanguage.ES -> "Por artista"
            AppLanguage.FR -> "Par artiste"
            AppLanguage.ID -> "Menurut Artis"
            AppLanguage.IT -> "Per artista"
            AppLanguage.PL -> "Według wykonawcy"
            AppLanguage.PT -> "Por artista"
            AppLanguage.KO -> "아티스트순"
        }
        TrackSortField.DURATION -> when (language) {
            AppLanguage.RU -> "По длительности"
            AppLanguage.EN -> "By Duration"
            AppLanguage.ZH_TW -> "依時長"
            AppLanguage.JA -> "長さ順"
            AppLanguage.DE -> "Nach Dauer"
            AppLanguage.ES -> "Por duración"
            AppLanguage.FR -> "Par durée"
            AppLanguage.ID -> "Menurut Durasi"
            AppLanguage.IT -> "Per durata"
            AppLanguage.PL -> "Według czasu trwania"
            AppLanguage.PT -> "Por duração"
            AppLanguage.KO -> "재생 시간순"
        }
        TrackSortField.YEAR -> when (language) {
            AppLanguage.RU -> "По году"
            AppLanguage.EN -> "By Year"
            AppLanguage.ZH_TW -> "依年份"
            AppLanguage.JA -> "年順"
            AppLanguage.DE -> "Nach Jahr"
            AppLanguage.ES -> "Por año"
            AppLanguage.FR -> "Par année"
            AppLanguage.ID -> "Menurut Tahun"
            AppLanguage.IT -> "Per anno"
            AppLanguage.PL -> "Według roku"
            AppLanguage.PT -> "Por ano"
            AppLanguage.KO -> "연도순"
        }
        TrackSortField.TRACK_NUMBER -> when (language) {
            AppLanguage.RU -> "По номеру трека"
            AppLanguage.EN -> "By Track Number"
            AppLanguage.ZH_TW -> "依曲目編號"
            AppLanguage.JA -> "トラック番号順"
            AppLanguage.DE -> "Nach Titelnummer"
            AppLanguage.ES -> "Por número de pista"
            AppLanguage.FR -> "Par numéro de piste"
            AppLanguage.ID -> "Menurut Nomor Lagu"
            AppLanguage.IT -> "Per numero traccia"
            AppLanguage.PL -> "Według numeru utworu"
            AppLanguage.PT -> "Por número da faixa"
            AppLanguage.KO -> "트랙 번호순"
        }
        TrackSortField.DATE_ADDED -> when (language) {
            AppLanguage.RU -> "По дате добавления"
            AppLanguage.EN -> "By Date Added"
            AppLanguage.ZH_TW -> "依新增日期"
            AppLanguage.JA -> "追加日順"
            AppLanguage.DE -> "Nach Hinzufügedatum"
            AppLanguage.ES -> "Por fecha de adición"
            AppLanguage.FR -> "Par date d'ajout"
            AppLanguage.ID -> "Menurut Tanggal Ditambahkan"
            AppLanguage.IT -> "Per data di aggiunta"
            AppLanguage.PL -> "Według daty dodania"
            AppLanguage.PT -> "Por data de adição"
            AppLanguage.KO -> "추가된 날짜순"
        }
    }

    fun albumSortFieldLabel(field: AlbumSortField): String = when (field) {
        AlbumSortField.TITLE -> trackSortFieldLabel(TrackSortField.TITLE)
        AlbumSortField.ARTIST -> trackSortFieldLabel(TrackSortField.ARTIST)
        AlbumSortField.TRACK_COUNT -> when (language) {
            AppLanguage.RU -> "По числу треков"
            AppLanguage.EN -> "By Track Count"
            AppLanguage.ZH_TW -> "依曲目數量"
            AppLanguage.JA -> "曲数順"
            AppLanguage.DE -> "Nach Titelanzahl"
            AppLanguage.ES -> "Por cantidad de pistas"
            AppLanguage.FR -> "Par nombre de titres"
            AppLanguage.ID -> "Menurut Jumlah Lagu"
            AppLanguage.IT -> "Per numero di brani"
            AppLanguage.PL -> "Według liczby utworów"
            AppLanguage.PT -> "Por número de faixas"
            AppLanguage.KO -> "곡 수순"
        }
        AlbumSortField.DATE_ADDED -> trackSortFieldLabel(TrackSortField.DATE_ADDED)
    }

    fun artistSortFieldLabel(field: ArtistSortField): String = when (field) {
        ArtistSortField.NAME -> when (language) {
            AppLanguage.RU -> "По имени"
            AppLanguage.EN -> "By Name"
            AppLanguage.ZH_TW -> "依名稱"
            AppLanguage.JA -> "名前順"
            AppLanguage.DE -> "Nach Name"
            AppLanguage.ES -> "Por nombre"
            AppLanguage.FR -> "Par nom"
            AppLanguage.ID -> "Menurut Nama"
            AppLanguage.IT -> "Per nome"
            AppLanguage.PL -> "Według nazwy"
            AppLanguage.PT -> "Por nome"
            AppLanguage.KO -> "이름순"
        }
        ArtistSortField.TRACK_COUNT -> albumSortFieldLabel(AlbumSortField.TRACK_COUNT)
        ArtistSortField.ALBUM_COUNT -> when (language) {
            AppLanguage.RU -> "По числу альбомов"
            AppLanguage.EN -> "By Album Count"
            AppLanguage.ZH_TW -> "依專輯數量"
            AppLanguage.JA -> "アルバム数順"
            AppLanguage.DE -> "Nach Albenanzahl"
            AppLanguage.ES -> "Por cantidad de álbumes"
            AppLanguage.FR -> "Par nombre d'albums"
            AppLanguage.ID -> "Menurut Jumlah Album"
            AppLanguage.IT -> "Per numero di album"
            AppLanguage.PL -> "Według liczby albumów"
            AppLanguage.PT -> "Por número de álbuns"
            AppLanguage.KO -> "앨범 수순"
        }
    }

    fun playlistSortFieldLabel(field: PlaylistSortField): String = when (field) {
        PlaylistSortField.CUSTOM -> when (language) {
            AppLanguage.RU -> "Пользовательский"
            AppLanguage.EN -> "Custom Order"
            AppLanguage.ZH_TW -> "自訂順序"
            AppLanguage.JA -> "カスタム順"
            AppLanguage.DE -> "Benutzerdefiniert"
            AppLanguage.ES -> "Orden personalizado"
            AppLanguage.FR -> "Ordre personnalisé"
            AppLanguage.ID -> "Urutan Kustom"
            AppLanguage.IT -> "Ordine personalizzato"
            AppLanguage.PL -> "Własna kolejność"
            AppLanguage.PT -> "Ordem personalizada"
            AppLanguage.KO -> "사용자 지정"
        }
        PlaylistSortField.TITLE -> trackSortFieldLabel(TrackSortField.TITLE)
        PlaylistSortField.TRACK_COUNT -> albumSortFieldLabel(AlbumSortField.TRACK_COUNT)
        PlaylistSortField.CREATED_AT -> when (language) {
            AppLanguage.RU -> "По дате создания"
            AppLanguage.EN -> "By Creation Date"
            AppLanguage.ZH_TW -> "依建立日期"
            AppLanguage.JA -> "作成日順"
            AppLanguage.DE -> "Nach Erstellungsdatum"
            AppLanguage.ES -> "Por fecha de creación"
            AppLanguage.FR -> "Par date de création"
            AppLanguage.ID -> "Menurut Tanggal Dibuat"
            AppLanguage.IT -> "Per data di creazione"
            AppLanguage.PL -> "Według daty utworzenia"
            AppLanguage.PT -> "Por data de criação"
            AppLanguage.KO -> "생성일순"
        }
    }

    fun sortOrderLabel(order: SortOrder): String = when (order) {
        SortOrder.ASC -> when (language) {
            AppLanguage.RU -> "По возрастанию"
            AppLanguage.EN -> "Ascending"
            AppLanguage.ZH_TW -> "升冪"
            AppLanguage.JA -> "昇順"
            AppLanguage.DE -> "Aufsteigend"
            AppLanguage.ES -> "Ascendente"
            AppLanguage.FR -> "Croissant"
            AppLanguage.ID -> "Naik"
            AppLanguage.IT -> "Crescente"
            AppLanguage.PL -> "Rosnąco"
            AppLanguage.PT -> "Crescente"
            AppLanguage.KO -> "오름차순"
        }
        SortOrder.DESC -> when (language) {
            AppLanguage.RU -> "По убыванию"
            AppLanguage.EN -> "Descending"
            AppLanguage.ZH_TW -> "降冪"
            AppLanguage.JA -> "降順"
            AppLanguage.DE -> "Absteigend"
            AppLanguage.ES -> "Descendente"
            AppLanguage.FR -> "Décroissant"
            AppLanguage.ID -> "Turun"
            AppLanguage.IT -> "Decrescente"
            AppLanguage.PL -> "Malejąco"
            AppLanguage.PT -> "Decrescente"
            AppLanguage.KO -> "내림차순"
        }
    }

    fun glowThemeModeLabel(mode: GlowThemeMode): String = when (mode) {
        GlowThemeMode.DYNAMIC_COVER -> when (language) {
            AppLanguage.RU -> "По обложке"
            AppLanguage.EN -> "By Cover Art"
            AppLanguage.ZH_TW -> "依封面"
            AppLanguage.JA -> "カバー連動"
            AppLanguage.DE -> "Nach Cover"
            AppLanguage.ES -> "Según portada"
            AppLanguage.FR -> "Selon la pochette"
            AppLanguage.ID -> "Sesuai Sampul"
            AppLanguage.IT -> "Dalla copertina"
            AppLanguage.PL -> "Według okładki"
            AppLanguage.PT -> "Pela capa"
            AppLanguage.KO -> "커버 기준"
        }
        GlowThemeMode.CUSTOM_COLOR -> when (language) {
            AppLanguage.RU -> "Свой цвет"
            AppLanguage.EN -> "Custom Color"
            AppLanguage.ZH_TW -> "自訂顏色"
            AppLanguage.JA -> "カスタムカラー"
            AppLanguage.DE -> "Eigene Farbe"
            AppLanguage.ES -> "Color propio"
            AppLanguage.FR -> "Couleur personnalisée"
            AppLanguage.ID -> "Warna Kustom"
            AppLanguage.IT -> "Colore personalizzato"
            AppLanguage.PL -> "Własny kolor"
            AppLanguage.PT -> "Cor personalizada"
            AppLanguage.KO -> "사용자 지정 색상"
        }
    }

    fun appThemeModeTitle(mode: AppThemeMode): String = when (mode) {
        AppThemeMode.DARK_COVER -> when (language) {
            AppLanguage.RU -> "Тёмная"
            AppLanguage.EN -> "Dark"
            AppLanguage.ZH_TW -> "深色"
            AppLanguage.JA -> "ダーク"
            AppLanguage.DE -> "Dunkel"
            AppLanguage.ES -> "Oscuro"
            AppLanguage.FR -> "Sombre"
            AppLanguage.ID -> "Gelap"
            AppLanguage.IT -> "Scuro"
            AppLanguage.PL -> "Ciemny"
            AppLanguage.PT -> "Escuro"
            AppLanguage.KO -> "다크"
        }
        AppThemeMode.DARK_CONTRAST -> when (language) {
            AppLanguage.RU -> "Тёмная, высокая контрастность"
            AppLanguage.EN -> "Dark, high contrast"
            AppLanguage.ZH_TW -> "深色（高對比）"
            AppLanguage.JA -> "ダーク（高コントラスト）"
            AppLanguage.DE -> "Dunkel, hoher Kontrast"
            AppLanguage.ES -> "Oscuro, alto contraste"
            AppLanguage.FR -> "Sombre, contraste élevé"
            AppLanguage.ID -> "Gelap, kontras tinggi"
            AppLanguage.IT -> "Scuro, contrasto elevato"
            AppLanguage.PL -> "Ciemny, wysoki kontrast"
            AppLanguage.PT -> "Escuro, alto contraste"
            AppLanguage.KO -> "다크, 고대비"
        }
        AppThemeMode.LIGHT_COVER -> when (language) {
            AppLanguage.RU -> "Светлая"
            AppLanguage.EN -> "Light"
            AppLanguage.ZH_TW -> "淺色"
            AppLanguage.JA -> "ライト"
            AppLanguage.DE -> "Hell"
            AppLanguage.ES -> "Claro"
            AppLanguage.FR -> "Clair"
            AppLanguage.ID -> "Terang"
            AppLanguage.IT -> "Chiaro"
            AppLanguage.PL -> "Jasny"
            AppLanguage.PT -> "Claro"
            AppLanguage.KO -> "라이트"
        }
        AppThemeMode.LIGHT_CONTRAST -> when (language) {
            AppLanguage.RU -> "Светлая, высокая контрастность"
            AppLanguage.EN -> "Light, high contrast"
            AppLanguage.ZH_TW -> "淺色（高對比）"
            AppLanguage.JA -> "ライト（高コントラスト）"
            AppLanguage.DE -> "Hell, hoher Kontrast"
            AppLanguage.ES -> "Claro, alto contraste"
            AppLanguage.FR -> "Clair, contraste élevé"
            AppLanguage.ID -> "Terang, kontras tinggi"
            AppLanguage.IT -> "Chiaro, contrasto elevato"
            AppLanguage.PL -> "Jasny, wysoki kontrast"
            AppLanguage.PT -> "Claro, alto contraste"
            AppLanguage.KO -> "라이트, 고대비"
        }
    }

    fun appThemeModeSubtitle(mode: AppThemeMode): String = when (mode) {
        AppThemeMode.DARK_COVER, AppThemeMode.LIGHT_COVER -> when (language) {
            AppLanguage.RU -> "Фон плеера цвета обложки"
            AppLanguage.EN -> "Cover-colored player background"
            AppLanguage.ZH_TW -> "播放器背景採用封面顏色"
            AppLanguage.JA -> "プレイヤー背景をカバー色に"
            AppLanguage.DE -> "Player-Hintergrund in Coverfarbe"
            AppLanguage.ES -> "Fondo del reproductor del color de la portada"
            AppLanguage.FR -> "Fond du lecteur couleur pochette"
            AppLanguage.ID -> "Latar pemutar sesuai warna sampul"
            AppLanguage.IT -> "Sfondo lettore del colore della copertina"
            AppLanguage.PL -> "Tło odtwarzacza w kolorze okładki"
            AppLanguage.PT -> "Fundo do player na cor da capa"
            AppLanguage.KO -> "커버 색상 플레이어 배경"
        }
        AppThemeMode.DARK_CONTRAST -> when (language) {
            AppLanguage.RU -> "Чёрный фон и подсветка по бокам"
            AppLanguage.EN -> "Black background and side glow"
            AppLanguage.ZH_TW -> "純黑背景與側邊光暈"
            AppLanguage.JA -> "黒背景とサイドグロー"
            AppLanguage.DE -> "Schwarzer Hintergrund und Seitenleuchten"
            AppLanguage.ES -> "Fondo negro y brillo lateral"
            AppLanguage.FR -> "Fond noir et lueur latérale"
            AppLanguage.ID -> "Latar hitam dan cahaya samping"
            AppLanguage.IT -> "Sfondo nero e bagliore laterale"
            AppLanguage.PL -> "Czarne tło i boczna poświata"
            AppLanguage.PT -> "Fundo preto e brilho lateral"
            AppLanguage.KO -> "검은 배경 및 측면 글로우"
        }
        AppThemeMode.LIGHT_CONTRAST -> when (language) {
            AppLanguage.RU -> "Белый фон и подсветка по бокам"
            AppLanguage.EN -> "White background and side glow"
            AppLanguage.ZH_TW -> "純白背景與側邊光暈"
            AppLanguage.JA -> "白背景とサイドグロー"
            AppLanguage.DE -> "Weißer Hintergrund und Seitenleuchten"
            AppLanguage.ES -> "Fondo blanco y brillo lateral"
            AppLanguage.FR -> "Fond blanc et lueur latérale"
            AppLanguage.ID -> "Latar putih dan cahaya samping"
            AppLanguage.IT -> "Sfondo bianco e bagliore laterale"
            AppLanguage.PL -> "Białe tło i boczna poświata"
            AppLanguage.PT -> "Fundo branco e brilho lateral"
            AppLanguage.KO -> "흰색 배경 및 측면 글로우"
        }
    }

    val glowColorSubheader: String
        get() = when (language) {
            AppLanguage.RU -> "Цвет подсветки и акцента"
            AppLanguage.EN -> "Glow and accent color"
            AppLanguage.ZH_TW -> "光暈與強調色"
            AppLanguage.JA -> "グローとアクセントカラー"
            AppLanguage.DE -> "Leucht- und Akzentfarbe"
            AppLanguage.ES -> "Color de brillo y acento"
            AppLanguage.FR -> "Couleur de lueur et d'accent"
            AppLanguage.ID -> "Warna cahaya dan aksen"
            AppLanguage.IT -> "Colore bagliore e accento"
            AppLanguage.PL -> "Kolor poświaty i akcentu"
            AppLanguage.PT -> "Cor de brilho e destaque"
            AppLanguage.KO -> "글로우 및 강조 색상"
        }

    fun statsPeriodLabel(period: StatsPeriod): String = when (period) {
        StatsPeriod.TODAY -> when (language) {
            AppLanguage.RU -> "Сегодня"
            AppLanguage.EN -> "Today"
            AppLanguage.ZH_TW -> "今天"
            AppLanguage.JA -> "今日"
            AppLanguage.DE -> "Heute"
            AppLanguage.ES -> "Hoy"
            AppLanguage.FR -> "Aujourd'hui"
            AppLanguage.ID -> "Hari Ini"
            AppLanguage.IT -> "Oggi"
            AppLanguage.PL -> "Dzisiaj"
            AppLanguage.PT -> "Hoje"
            AppLanguage.KO -> "오늘"
        }
        StatsPeriod.DAYS_7 -> formatDays(7)
        StatsPeriod.DAYS_30 -> formatDays(30)
        StatsPeriod.ALL_TIME -> when (language) {
            AppLanguage.RU -> "За всё время"
            AppLanguage.EN -> "All Time"
            AppLanguage.ZH_TW -> "所有時間"
            AppLanguage.JA -> "全期間"
            AppLanguage.DE -> "Gesamte Zeit"
            AppLanguage.ES -> "Todo el tiempo"
            AppLanguage.FR -> "Depuis le début"
            AppLanguage.ID -> "Sepanjang Waktu"
            AppLanguage.IT -> "Sempre"
            AppLanguage.PL -> "Cały czas"
            AppLanguage.PT -> "Todo o período"
            AppLanguage.KO -> "전체 기간"
        }
    }

    val crossfadeOff: String
        get() = when (language) {
            AppLanguage.RU -> "Выкл."
            AppLanguage.EN -> "Off"
            AppLanguage.ZH_TW -> "關閉"
            AppLanguage.JA -> "オフ"
            AppLanguage.DE -> "Aus"
            AppLanguage.ES -> "Desactivado"
            AppLanguage.FR -> "Désactivé"
            AppLanguage.ID -> "Mati"
            AppLanguage.IT -> "Disattivato"
            AppLanguage.PL -> "Wył."
            AppLanguage.PT -> "Desativado"
            AppLanguage.KO -> "끔"
        }

    fun notifStatsCleared(): String = when (language) {
        AppLanguage.RU -> "Статистика прослушиваний очищена"
        AppLanguage.EN -> "Listening statistics cleared"
        AppLanguage.ZH_TW -> "已清除聆聽統計"
        AppLanguage.JA -> "再生統計を消去しました"
        AppLanguage.DE -> "Hörstatistiken gelöscht"
        AppLanguage.ES -> "Estadísticas de escucha borradas"
        AppLanguage.FR -> "Statistiques d'écoute effacées"
        AppLanguage.ID -> "Statistik mendengarkan dihapus"
        AppLanguage.IT -> "Statistiche di ascolto cancellate"
        AppLanguage.PL -> "Wyczyszczono statystyki słuchania"
        AppLanguage.PT -> "Estatísticas de reprodução limpas"
        AppLanguage.KO -> "감상 통계가 초기화되었습니다"
    }

    fun notifLanguageSelected(nativeName: String): String = when (language) {
        AppLanguage.RU -> "Язык интерфейса: $nativeName"
        AppLanguage.EN -> "Interface language: $nativeName"
        AppLanguage.ZH_TW -> "介面語言：$nativeName"
        AppLanguage.JA -> "表示言語: $nativeName"
        AppLanguage.DE -> "Sprache: $nativeName"
        AppLanguage.ES -> "Idioma: $nativeName"
        AppLanguage.FR -> "Langue : $nativeName"
        AppLanguage.ID -> "Bahasa: $nativeName"
        AppLanguage.IT -> "Lingua: $nativeName"
        AppLanguage.PL -> "Język: $nativeName"
        AppLanguage.PT -> "Idioma: $nativeName"
        AppLanguage.KO -> "언어: $nativeName"
    }

    fun notifLanRoomCreatedTitle(code: String): String = when (language) {
        AppLanguage.RU -> "Комната создана: $code"
        AppLanguage.EN -> "Room created: $code"
        AppLanguage.ZH_TW -> "已建立房間：$code"
        AppLanguage.JA -> "ルーム作成完了: $code"
        AppLanguage.DE -> "Raum erstellt: $code"
        AppLanguage.ES -> "Sala creada: $code"
        AppLanguage.FR -> "Salon créé : $code"
        AppLanguage.ID -> "Ruangan dibuat: $code"
        AppLanguage.IT -> "Stanza creata: $code"
        AppLanguage.PL -> "Utworzono pokój: $code"
        AppLanguage.PT -> "Sala criada: $code"
        AppLanguage.KO -> "방 생성됨: $code"
    }

    fun notifLanRoomCreatedSubtitle(): String = when (language) {
        AppLanguage.RU -> "Участники в одной сети Wi-Fi могут подключиться по коду"
        AppLanguage.EN -> "Peers on the same Wi-Fi network can join with this code"
        AppLanguage.ZH_TW -> "同一 Wi-Fi 網路下的裝置可輸入代碼加入"
        AppLanguage.JA -> "同じWi-Fi内の端末がコードで参加できます"
        AppLanguage.DE -> "Geräte im selben WLAN können mit diesem Code beitreten"
        AppLanguage.ES -> "Los dispositivos en la misma red Wi-Fi pueden unirse con el código"
        AppLanguage.FR -> "Les appareils sur le même Wi-Fi peuvent rejoindre avec ce code"
        AppLanguage.ID -> "Perangkat di Wi-Fi yang sama dapat bergabung dengan kode ini"
        AppLanguage.IT -> "I dispositivi sulla stessa rete Wi-Fi possono unirsi col codice"
        AppLanguage.PL -> "Urządzenia w tej samej sieci Wi-Fi mogą dołączyć za pomocą kodu"
        AppLanguage.PT -> "Dispositivos no mesmo Wi-Fi podem entrar com este código"
        AppLanguage.KO -> "같은 Wi-Fi 네트워크의 기기가 코드로 참여할 수 있습니다"
    }

    fun notifLanJoinedTitle(code: String): String = when (language) {
        AppLanguage.RU -> "Подключено к комнате $code"
        AppLanguage.EN -> "Connected to room $code"
        AppLanguage.ZH_TW -> "已連線至房間 $code"
        AppLanguage.JA -> "ルーム $code に接続しました"
        AppLanguage.DE -> "Verbunden mit Raum $code"
        AppLanguage.ES -> "Conectado a la sala $code"
        AppLanguage.FR -> "Connecté au salon $code"
        AppLanguage.ID -> "Terhubung ke ruangan $code"
        AppLanguage.IT -> "Connesso alla stanza $code"
        AppLanguage.PL -> "Połączono z pokojem $code"
        AppLanguage.PT -> "Conectado à sala $code"
        AppLanguage.KO -> "$code 방에 연결됨"
    }

    fun notifLanJoinedSubtitle(): String = when (language) {
        AppLanguage.RU -> "Синхронизация очереди активна"
        AppLanguage.EN -> "Shared queue synchronization is active"
        AppLanguage.ZH_TW -> "佇列同步已啟用"
        AppLanguage.JA -> "キュー同期が有効です"
        AppLanguage.DE -> "Warteschlangen-Synchronisierung aktiv"
        AppLanguage.ES -> "Sincronización de cola activa"
        AppLanguage.FR -> "Synchronisation de la file active"
        AppLanguage.ID -> "Sinkronisasi antrean aktif"
        AppLanguage.IT -> "Sincronizzazione coda attiva"
        AppLanguage.PL -> "Synchronizacja kolejki jest aktywna"
        AppLanguage.PT -> "Sincronização da fila ativa"
        AppLanguage.KO -> "대기열 동기화 활성화됨"
    }

    fun notifLanLeftTitle(): String = when (language) {
        AppLanguage.RU -> "Сессия совместного прослушивания завершена"
        AppLanguage.EN -> "Listen Together session ended"
        AppLanguage.ZH_TW -> "已結束一起聆聽工作階段"
        AppLanguage.JA -> "一緒聴きセッションを終了しました"
        AppLanguage.DE -> "Gemeinsame Sitzung beendet"
        AppLanguage.ES -> "Sesión compartida finalizada"
        AppLanguage.FR -> "Session d'écoute partagée terminée"
        AppLanguage.ID -> "Sesi Dengar Bareng berakhir"
        AppLanguage.IT -> "Sessione di ascolto condiviso terminata"
        AppLanguage.PL -> "Zakończono sesję wspólnego słuchania"
        AppLanguage.PT -> "Sessão Ouvir Juntos encerrada"
        AppLanguage.KO -> "함께 듣기 세션이 종료되었습니다"
    }

    fun notifLanLeftSubtitle(): String = when (language) {
        AppLanguage.RU -> "Временный кэш очищен"
        AppLanguage.EN -> "Temporary session cache cleaned"
        AppLanguage.ZH_TW -> "已清理暫存快取"
        AppLanguage.JA -> "一時キャッシュを整理しました"
        AppLanguage.DE -> "Temporärer Sitzungs-Cache bereinigt"
        AppLanguage.ES -> "Caché temporal limpiada"
        AppLanguage.FR -> "Cache temporaire nettoyé"
        AppLanguage.ID -> "Cache sesi sementara dibersihkan"
        AppLanguage.IT -> "Cache temporanea pulita"
        AppLanguage.PL -> "Wyczyszczono pamięć tymczasową"
        AppLanguage.PT -> "Cache temporário limpo"
        AppLanguage.KO -> "임시 캐시가 정리되었습니다"
    }

    fun notifLanSharedTrackAdded(): String = when (language) {
        AppLanguage.RU -> "Отправлено в общую очередь LAN"
        AppLanguage.EN -> "Sent to shared LAN queue"
        AppLanguage.ZH_TW -> "已傳送至區域網路共享佇列"
        AppLanguage.JA -> "共有LANキューに送信しました"
        AppLanguage.DE -> "An gemeinsame LAN-Warteschlange gesendet"
        AppLanguage.ES -> "Enviado a la cola LAN compartida"
        AppLanguage.FR -> "Envoyé à la file LAN partagée"
        AppLanguage.ID -> "Dikirim ke antrean LAN bersama"
        AppLanguage.IT -> "Inviato alla coda LAN condivisa"
        AppLanguage.PL -> "Wysłano do wspólnej kolejki LAN"
        AppLanguage.PT -> "Enviado para a fila LAN compartilhada"
        AppLanguage.KO -> "공유 LAN 대기열로 전송됨"
    }

    fun notifLanCacheCleared(): String = when (language) {
        AppLanguage.RU -> "Кэш совместного прослушивания очищен"
        AppLanguage.EN -> "LAN session cache cleared"
        AppLanguage.ZH_TW -> "已清除區域網路快取"
        AppLanguage.JA -> "LANセッションキャッシュを消去しました"
        AppLanguage.DE -> "LAN-Sitzungs-Cache geleert"
        AppLanguage.ES -> "Caché de sesión LAN borrada"
        AppLanguage.FR -> "Cache de session LAN vidé"
        AppLanguage.ID -> "Cache sesi LAN dihapus"
        AppLanguage.IT -> "Cache sessione LAN svuotata"
        AppLanguage.PL -> "Wyczyszczono pamięć podręczną LAN"
        AppLanguage.PT -> "Cache da sessão LAN limpo"
        AppLanguage.KO -> "LAN 세션 캐시가 삭제되었습니다"
    }

    fun notifAllFoldersSelected(): String = when (language) {
        AppLanguage.RU -> "Выбраны все папки"
        AppLanguage.EN -> "All folders selected"
        AppLanguage.ZH_TW -> "已選取所有資料夾"
        AppLanguage.JA -> "すべてのフォルダを選択しました"
        AppLanguage.DE -> "Alle Ordner ausgewählt"
        AppLanguage.ES -> "Todas las carpetas seleccionadas"
        AppLanguage.FR -> "Tous les dossiers sélectionnés"
        AppLanguage.ID -> "Semua folder dipilih"
        AppLanguage.IT -> "Tutte le cartelle selezionate"
        AppLanguage.PL -> "Zaznaczono wszystkie foldery"
        AppLanguage.PT -> "Todas as pastas selecionadas"
        AppLanguage.KO -> "모든 폴더가 선택되었습니다"
    }

    fun notifFolderFilterReset(): String = when (language) {
        AppLanguage.RU -> "Фильтр папок сброшен"
        AppLanguage.EN -> "Folder filter reset"
        AppLanguage.ZH_TW -> "已重設資料夾篩選"
        AppLanguage.JA -> "フォルダフィルタをリセットしました"
        AppLanguage.DE -> "Ordnerfilter zurückgesetzt"
        AppLanguage.ES -> "Filtro de carpetas restablecido"
        AppLanguage.FR -> "Filtre des dossiers réinitialisé"
        AppLanguage.ID -> "Filter folder diatur ulang"
        AppLanguage.IT -> "Filtro cartelle ripristinato"
        AppLanguage.PL -> "Zresetowano filtr folderów"
        AppLanguage.PT -> "Filtro de pastas redefinido"
        AppLanguage.KO -> "폴더 필터가 재설정되었습니다"
    }

    fun notifPlaylistCreatedTitle(playlistTitle: String): String = when (language) {
        AppLanguage.RU -> "Плейлист создан: «$playlistTitle»"
        AppLanguage.EN -> "Playlist created: \"$playlistTitle\""
        AppLanguage.ZH_TW -> "已建立播放清單：「$playlistTitle」"
        AppLanguage.JA -> "プレイリスト作成: 「$playlistTitle」"
        AppLanguage.DE -> "Playlist erstellt: „$playlistTitle“"
        AppLanguage.ES -> "Lista creada: «$playlistTitle»"
        AppLanguage.FR -> "Playlist créée : « $playlistTitle »"
        AppLanguage.ID -> "Playlist dibuat: \"$playlistTitle\""
        AppLanguage.IT -> "Playlist creata: «$playlistTitle»"
        AppLanguage.PL -> "Utworzono playlistę: „$playlistTitle”"
        AppLanguage.PT -> "Playlist criada: \"$playlistTitle\""
        AppLanguage.KO -> "플레이리스트 생성됨: '$playlistTitle'"
    }

    fun notifPlaylistDeleted(): String = when (language) {
        AppLanguage.RU -> "Плейлист удалён"
        AppLanguage.EN -> "Playlist deleted"
        AppLanguage.ZH_TW -> "已刪除播放清單"
        AppLanguage.JA -> "プレイリストを削除しました"
        AppLanguage.DE -> "Playlist gelöscht"
        AppLanguage.ES -> "Lista eliminada"
        AppLanguage.FR -> "Playlist supprimée"
        AppLanguage.ID -> "Playlist dihapus"
        AppLanguage.IT -> "Playlist eliminata"
        AppLanguage.PL -> "Usunięto playlistę"
        AppLanguage.PT -> "Playlist excluída"
        AppLanguage.KO -> "플레이리스트가 삭제되었습니다"
    }

    fun notifPlaylistTracksAddedTitle(playlistTitle: String): String = when (language) {
        AppLanguage.RU -> "Плейлист «$playlistTitle» пополнен"
        AppLanguage.EN -> "Added to \"$playlistTitle\""
        AppLanguage.ZH_TW -> "已加入「$playlistTitle」"
        AppLanguage.JA -> "「$playlistTitle」に追加しました"
        AppLanguage.DE -> "Zu „$playlistTitle“ hinzugefügt"
        AppLanguage.ES -> "Añadido a «$playlistTitle»"
        AppLanguage.FR -> "Ajouté à « $playlistTitle »"
        AppLanguage.ID -> "Ditambahkan ke \"$playlistTitle\""
        AppLanguage.IT -> "Aggiunto a «$playlistTitle»"
        AppLanguage.PL -> "Dodano do „$playlistTitle”"
        AppLanguage.PT -> "Adicionado a \"$playlistTitle\""
        AppLanguage.KO -> "'$playlistTitle'에 추가됨"
    }

    fun notifPlaylistDuplicatesSkippedSubtitle(addedCount: Int, skippedCount: Int): String {
        val addedStr = formatTracksCount(addedCount)
        return when (language) {
            AppLanguage.RU -> "+$addedStr • пропущено дубликатов: $skippedCount"
            AppLanguage.EN -> "+$addedStr • skipped duplicates: $skippedCount"
            AppLanguage.ZH_TW -> "+$addedStr • 已略過重複：$skippedCount"
            AppLanguage.JA -> "+$addedStr • 重複スキップ: $skippedCount"
            AppLanguage.DE -> "+$addedStr • Duplikate übersprungen: $skippedCount"
            AppLanguage.ES -> "+$addedStr • duplicados omitidos: $skippedCount"
            AppLanguage.FR -> "+$addedStr • doublons ignorés : $skippedCount"
            AppLanguage.ID -> "+$addedStr • duplikat dilewati: $skippedCount"
            AppLanguage.IT -> "+$addedStr • duplicati saltati: $skippedCount"
            AppLanguage.PL -> "+$addedStr • pominięto duplikatów: $skippedCount"
            AppLanguage.PT -> "+$addedStr • duplicadas ignoradas: $skippedCount"
            AppLanguage.KO -> "+$addedStr • 중복 건너뜀: $skippedCount"
        }
    }

    fun notifPlaylistTracksRemovedTitle(playlistTitle: String): String = when (language) {
        AppLanguage.RU -> "Обновлён плейлист «$playlistTitle»"
        AppLanguage.EN -> "Removed from \"$playlistTitle\""
        AppLanguage.ZH_TW -> "已從「$playlistTitle」移除"
        AppLanguage.JA -> "「$playlistTitle」から削除しました"
        AppLanguage.DE -> "Aus „$playlistTitle“ entfernt"
        AppLanguage.ES -> "Quitado de «$playlistTitle»"
        AppLanguage.FR -> "Retiré de « $playlistTitle »"
        AppLanguage.ID -> "Dihapus dari \"$playlistTitle\""
        AppLanguage.IT -> "Rimosso da «$playlistTitle»"
        AppLanguage.PL -> "Usunięto z „$playlistTitle”"
        AppLanguage.PT -> "Removido de \"$playlistTitle\""
        AppLanguage.KO -> "'$playlistTitle'에서 제거됨"
    }

    fun notifPlaylistCoverUpdated(): String = when (language) {
        AppLanguage.RU -> "Обложка плейлиста обновлена"
        AppLanguage.EN -> "Playlist cover updated"
        AppLanguage.ZH_TW -> "已更新播放清單封面"
        AppLanguage.JA -> "プレイリストのカバーを更新しました"
        AppLanguage.DE -> "Playlist-Cover aktualisiert"
        AppLanguage.ES -> "Portada de lista actualizada"
        AppLanguage.FR -> "Pochette de la playlist mise à jour"
        AppLanguage.ID -> "Sampul playlist diperbarui"
        AppLanguage.IT -> "Copertina playlist aggiornata"
        AppLanguage.PL -> "Zaktualizowano okładkę playlisty"
        AppLanguage.PT -> "Capa da playlist atualizada"
        AppLanguage.KO -> "플레이리스트 커버가 업데이트되었습니다"
    }

    fun notifArtistPhotoUpdated(): String = when (language) {
        AppLanguage.RU -> "Фото исполнителя обновлено"
        AppLanguage.EN -> "Artist photo updated"
        AppLanguage.ZH_TW -> "已更新演出者照片"
        AppLanguage.JA -> "アーティスト写真を更新しました"
        AppLanguage.DE -> "Künstlerfoto aktualisiert"
        AppLanguage.ES -> "Foto del artista actualizada"
        AppLanguage.FR -> "Photo de l'artiste mise à jour"
        AppLanguage.ID -> "Foto artis diperbarui"
        AppLanguage.IT -> "Foto artista aggiornata"
        AppLanguage.PL -> "Zaktualizowano zdjęcie wykonawcy"
        AppLanguage.PT -> "Foto do artista atualizada"
        AppLanguage.KO -> "아티스트 사진이 업데이트되었습니다"
    }

    fun notifPlayNextAdded(count: Int): String {
        val countStr = formatTracksCount(count)
        return when (language) {
            AppLanguage.RU -> "Включено следующим: $countStr"
            AppLanguage.EN -> "Playing next: $countStr"
            AppLanguage.ZH_TW -> "下一首播放：$countStr"
            AppLanguage.JA -> "次に再生: $countStr"
            AppLanguage.DE -> "Als Nächstes: $countStr"
            AppLanguage.ES -> "Reproducir a continuación: $countStr"
            AppLanguage.FR -> "Lire ensuite : $countStr"
            AppLanguage.ID -> "Putar berikutnya: $countStr"
            AppLanguage.IT -> "Riproduci successivo: $countStr"
            AppLanguage.PL -> "Odtwórz jako następne: $countStr"
            AppLanguage.PT -> "Tocar a seguir: $countStr"
            AppLanguage.KO -> "다음에 재생: $countStr"
        }
    }

    fun notifAddedToQueue(count: Int): String {
        val countStr = formatTracksCount(count)
        return when (language) {
            AppLanguage.RU -> "Добавлено в очередь: $countStr"
            AppLanguage.EN -> "Added to queue: $countStr"
            AppLanguage.ZH_TW -> "已加入佇列：$countStr"
            AppLanguage.JA -> "キューに追加: $countStr"
            AppLanguage.DE -> "Zur Warteschlange hinzugefügt: $countStr"
            AppLanguage.ES -> "Añadido a la cola: $countStr"
            AppLanguage.FR -> "Ajouté à la file d'attente : $countStr"
            AppLanguage.ID -> "Ditambahkan ke antrean: $countStr"
            AppLanguage.IT -> "Aggiunto alla coda: $countStr"
            AppLanguage.PL -> "Dodano do kolejki: $countStr"
            AppLanguage.PT -> "Adicionado à fila: $countStr"
            AppLanguage.KO -> "대기열에 추가됨: $countStr"
        }
    }

    fun notifShuffleStartedTitle(trackTitle: String): String = when (language) {
        AppLanguage.RU -> "Случайный выбор: $trackTitle"
        AppLanguage.EN -> "Shuffle pick: $trackTitle"
        AppLanguage.ZH_TW -> "隨機播放：$trackTitle"
        AppLanguage.JA -> "シャッフル再生: $trackTitle"
        AppLanguage.DE -> "Zufallswiedergabe: $trackTitle"
        AppLanguage.ES -> "Selección aleatoria: $trackTitle"
        AppLanguage.FR -> "Lecture aléatoire : $trackTitle"
        AppLanguage.ID -> "Pilihan acak: $trackTitle"
        AppLanguage.IT -> "Riproduzione casuale: $trackTitle"
        AppLanguage.PL -> "Losowy wybór: $trackTitle"
        AppLanguage.PT -> "Escolha aleatória: $trackTitle"
        AppLanguage.KO -> "셔플 재생: $trackTitle"
    }

    fun notifSleepTimerOff(): String = when (language) {
        AppLanguage.RU -> "Таймер сна отключён"
        AppLanguage.EN -> "Sleep timer turned off"
        AppLanguage.ZH_TW -> "已關閉睡眠定時器"
        AppLanguage.JA -> "スリープタイマーをオフにしました"
        AppLanguage.DE -> "Schlaftimer deaktiviert"
        AppLanguage.ES -> "Temporizador desactivado"
        AppLanguage.FR -> "Minuteur de veille désactivé"
        AppLanguage.ID -> "Timer tidur dimatikan"
        AppLanguage.IT -> "Timer di spegnimento disattivato"
        AppLanguage.PL -> "Wyłącznik czasowy wyłączony"
        AppLanguage.PT -> "Timer de suspensão desativado"
        AppLanguage.KO -> "취침 타이머가 꺼졌습니다"
    }

    fun notifSleepTimerSetTitle(minutes: Int): String {
        val minStr = formatMinutes(minutes)
        return when (language) {
            AppLanguage.RU -> "Таймер сна: $minStr"
            AppLanguage.EN -> "Sleep timer: $minStr"
            AppLanguage.ZH_TW -> "睡眠定時器：$minStr"
            AppLanguage.JA -> "スリープタイマー: $minStr"
            AppLanguage.DE -> "Schlaftimer: $minStr"
            AppLanguage.ES -> "Temporizador: $minStr"
            AppLanguage.FR -> "Minuteur de veille : $minStr"
            AppLanguage.ID -> "Timer tidur: $minStr"
            AppLanguage.IT -> "Timer spegnimento: $minStr"
            AppLanguage.PL -> "Wyłącznik czasowy: $minStr"
            AppLanguage.PT -> "Timer de suspensão: $minStr"
            AppLanguage.KO -> "취침 타이머: $minStr"
        }
    }

    fun notifSleepTimerSetSubtitle(fadeSec: Int = 30): String {
        val secStr = formatSeconds(fadeSec)
        return when (language) {
            AppLanguage.RU -> "Плавное затухание звука за $secStr до окончания"
            AppLanguage.EN -> "Smooth volume fade-out during the last $secStr"
            AppLanguage.ZH_TW -> "結束前 $secStr 平滑淡出音量"
            AppLanguage.JA -> "終了前の $secStr 間で音量をフェードアウト"
            AppLanguage.DE -> "Sanftes Ausblenden in den letzten $secStr"
            AppLanguage.ES -> "Atenuación suave durante los últimos $secStr"
            AppLanguage.FR -> "Fondu sonore progressif durant les $secStr finales"
            AppLanguage.ID -> "Volume melembut selama $secStr terakhir"
            AppLanguage.IT -> "Dissolvenza volume negli ultimi $secStr"
            AppLanguage.PL -> "Płynne wyciszanie przez ostatnie $secStr"
            AppLanguage.PT -> "Redução gradual do volume nos últimos $secStr"
            AppLanguage.KO -> "종료 전 $secStr 동안 서서히 볼륨 감소"
        }
    }

    fun notifSleepTimerFinishedTitle(): String = when (language) {
        AppLanguage.RU -> "Таймер сна завершён"
        AppLanguage.EN -> "Sleep timer finished"
        AppLanguage.ZH_TW -> "睡眠定時器已結束"
        AppLanguage.JA -> "スリープタイマーが終了しました"
        AppLanguage.DE -> "Schlaftimer abgelaufen"
        AppLanguage.ES -> "Temporizador finalizado"
        AppLanguage.FR -> "Minuteur de veille terminé"
        AppLanguage.ID -> "Timer tidur selesai"
        AppLanguage.IT -> "Timer di spegnimento completato"
        AppLanguage.PL -> "Wyłącznik czasowy zakończył odliczanie"
        AppLanguage.PT -> "Timer de suspensão concluído"
        AppLanguage.KO -> "취침 타이머가 완료되었습니다"
    }

    fun notifSleepTimerFinishedSubtitle(): String = when (language) {
        AppLanguage.RU -> "Воспроизведение приостановлено"
        AppLanguage.EN -> "Playback paused"
        AppLanguage.ZH_TW -> "已暫停播放"
        AppLanguage.JA -> "再生を一時停止しました"
        AppLanguage.DE -> "Wiedergabe pausiert"
        AppLanguage.ES -> "Reproducción en pausa"
        AppLanguage.FR -> "Lecture mise en pause"
        AppLanguage.ID -> "Pemutaran dijeda"
        AppLanguage.IT -> "Riproduzione in pausa"
        AppLanguage.PL -> "Wstrzymano odtwarzanie"
        AppLanguage.PT -> "Reprodução pausada"
        AppLanguage.KO -> "재생이 일시정지되었습니다"
    }

    val artistPhotoSheetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выбор фото исполнителя"
            AppLanguage.EN -> "Choose Artist Photo"
            AppLanguage.ZH_TW -> "選擇演出者照片"
            AppLanguage.JA -> "アーティスト写真を選択"
            AppLanguage.DE -> "Künstlerfoto auswählen"
            AppLanguage.ES -> "Elegir foto del artista"
            AppLanguage.FR -> "Choisir la photo de l'artiste"
            AppLanguage.ID -> "Pilih Foto Artis"
            AppLanguage.IT -> "Scegli foto dell'artista"
            AppLanguage.PL -> "Wybierz zdjęcie wykonawcy"
            AppLanguage.PT -> "Escolher foto do artista"
            AppLanguage.KO -> "아티스트 사진 선택"
        }

    val searchingArtistPhotosText: String
        get() = when (language) {
            AppLanguage.RU -> "Поиск фотографий в онлайн-базах…"
            AppLanguage.EN -> "Searching photos across online databases…"
            AppLanguage.ZH_TW -> "正在線上資料庫搜尋照片…"
            AppLanguage.JA -> "オンラインデータベースから写真を検索中…"
            AppLanguage.DE -> "Suche nach Fotos in Online-Datenbanken…"
            AppLanguage.ES -> "Buscando fotos en bases de datos en línea…"
            AppLanguage.FR -> "Recherche de photos dans les bases en ligne…"
            AppLanguage.ID -> "Mencari foto di database online…"
            AppLanguage.IT -> "Ricerca foto nei database online…"
            AppLanguage.PL -> "Wyszukiwanie zdjęć w bazach online…"
            AppLanguage.PT -> "Pesquisando fotos em bancos de dados online…"
            AppLanguage.KO -> "온라인 데이터베이스에서 사진 검색 중…"
        }

    val noPhotosFoundOnlineSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Проверьте подключение к сети или выберите изображение из галереи."
            AppLanguage.EN -> "Check your network connection or pick an image from your device."
            AppLanguage.ZH_TW -> "請檢查網路連線，或從裝置相簿選取圖片。"
            AppLanguage.JA -> "ネットワーク接続を確認するか、端末から画像を選択してください。"
            AppLanguage.DE -> "Prüfen Sie die Internetverbindung oder wählen Sie ein Bild vom Gerät."
            AppLanguage.ES -> "Comprueba tu conexión o elige una imagen de tu dispositivo."
            AppLanguage.FR -> "Vérifiez votre connexion ou choisissez une image sur l'appareil."
            AppLanguage.ID -> "Periksa koneksi jaringan atau pilih gambar dari perangkat."
            AppLanguage.IT -> "Controlla la connessione o scegli un'immagine dal dispositivo."
            AppLanguage.PL -> "Sprawdź połączenie sieciowe lub wybierz obraz z urządzenia."
            AppLanguage.PT -> "Verifique sua conexão ou escolha uma imagem do dispositivo."
            AppLanguage.KO -> "네트워크 연결을 확인하거나 기기에서 이미지를 선택하세요."
        }

    val coverContentDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Обложка"
            AppLanguage.EN -> "Cover"
            AppLanguage.ZH_TW -> "封面"
            AppLanguage.JA -> "カバー"
            AppLanguage.DE -> "Cover"
            AppLanguage.ES -> "Portada"
            AppLanguage.FR -> "Pochette"
            AppLanguage.ID -> "Sampul"
            AppLanguage.IT -> "Copertina"
            AppLanguage.PL -> "Okładka"
            AppLanguage.PT -> "Capa"
            AppLanguage.KO -> "커버"
        }

    val coverShortLabel: String get() = coverContentDesc

    val playlistNamePlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "Введите название…"
            AppLanguage.EN -> "Enter playlist name…"
            AppLanguage.ZH_TW -> "輸入播放清單名稱…"
            AppLanguage.JA -> "プレイリスト名を入力…"
            AppLanguage.DE -> "Namen eingeben…"
            AppLanguage.ES -> "Introduce un nombre…"
            AppLanguage.FR -> "Saisir un nom…"
            AppLanguage.ID -> "Masukkan nama…"
            AppLanguage.IT -> "Inserisci un nome…"
            AppLanguage.PL -> "Wpisz nazwę…"
            AppLanguage.PT -> "Digite o nome…"
            AppLanguage.KO -> "이름 입력…"
        }

    val createPlaylistButton: String
        get() = when (language) {
            AppLanguage.RU -> "Создать плейлист"
            AppLanguage.EN -> "Create Playlist"
            AppLanguage.ZH_TW -> "建立播放清單"
            AppLanguage.JA -> "プレイリストを作成"
            AppLanguage.DE -> "Playlist erstellen"
            AppLanguage.ES -> "Crear lista"
            AppLanguage.FR -> "Créer la playlist"
            AppLanguage.ID -> "Buat Playlist"
            AppLanguage.IT -> "Crea playlist"
            AppLanguage.PL -> "Utwórz playlistę"
            AppLanguage.PT -> "Criar playlist"
            AppLanguage.KO -> "플레이리스트 만들기"
        }

    val createPlaylistAction: String get() = createPlaylistButton

    fun duplicatesBadge(existing: Int, total: Int): String = when (language) {
        AppLanguage.RU -> "Дубликаты: $existing/$total"
        AppLanguage.EN -> "Duplicates: $existing/$total"
        AppLanguage.ZH_TW -> "重複：$existing/$total"
        AppLanguage.JA -> "重複: $existing/$total"
        AppLanguage.DE -> "Duplikate: $existing/$total"
        AppLanguage.ES -> "Duplicados: $existing/$total"
        AppLanguage.FR -> "Doublons : $existing/$total"
        AppLanguage.ID -> "Duplikat: $existing/$total"
        AppLanguage.IT -> "Duplicati: $existing/$total"
        AppLanguage.PL -> "Duplikaty: $existing/$total"
        AppLanguage.PT -> "Duplicadas: $existing/$total"
        AppLanguage.KO -> "중복: $existing/$total"
    }

    fun duplicateWarningPrompt(playlistTitle: String, existing: Int, total: Int, remaining: Int): String {
        val totalStr = formatTracksCount(total)
        val remainingStr = formatTracksCount(remaining)
        return when (language) {
            AppLanguage.RU -> "Плейлист «$playlistTitle»: уже есть $existing из $totalStr. Пропустить дубликаты и добавить оставшиеся ($remainingStr) или удалить существующие?"
            AppLanguage.EN -> "Playlist \"$playlistTitle\" already contains $existing of $totalStr. Skip duplicates and add the remaining ($remainingStr), or remove existing ones?"
            AppLanguage.ZH_TW -> "播放清單「$playlistTitle」已包含 $totalStr 中的 $existing 首。要略過重複並加入剩餘項目（$remainingStr），還是移除現有項目？"
            AppLanguage.JA -> "プレイリスト「$playlistTitle」には選択した $totalStr のうち $existing 曲が既に含まれています。重複をスキップして残り（$remainingStr）を追加しますか？"
            AppLanguage.DE -> "Playlist „$playlistTitle“ enthält bereits $existing von $totalStr. Duplikate überspringen ($remainingStr hinzufügen) oder vorhandene entfernen?"
            AppLanguage.ES -> "La lista «$playlistTitle» ya contiene $existing de $totalStr. ¿Omitir duplicadas y añadir las restantes ($remainingStr) o quitar las existentes?"
            AppLanguage.FR -> "La playlist « $playlistTitle » contient déjà $existing sur $totalStr. Ignorer les doublons ($remainingStr restants) ou retirer les existants ?"
            AppLanguage.ID -> "Playlist \"$playlistTitle\" sudah berisi $existing dari $totalStr. Lewati duplikat (tambah $remainingStr) atau hapus yang sudah ada?"
            AppLanguage.IT -> "La playlist «$playlistTitle» contiene già $existing su $totalStr. Saltare i duplicati (aggiungi $remainingStr) o rimuovere quelli esistenti?"
            AppLanguage.PL -> "Playlista „$playlistTitle” zawiera już $existing z $totalStr. Pominąć duplikaty (dodaj $remainingStr) czy usunąć istniejące?"
            AppLanguage.PT -> "A playlist \"$playlistTitle\" já contém $existing de $totalStr. Ignorar duplicadas (adicionar $remainingStr) ou remover as existentes?"
            AppLanguage.KO -> "'$playlistTitle'에 선택한 $totalStr 중 $existing 곡이 이미 있습니다. 중복을 건너뛰고 나머지($remainingStr)를 추가할까요, 아니면 기존 곡을 제거할까요?"
        }
    }

    fun allDuplicatesPrompt(playlistTitle: String, existing: Int): String {
        val existingStr = formatTracksCount(existing)
        return when (language) {
            AppLanguage.RU -> "Плейлист «$playlistTitle»: все выбранные треки ($existingStr) уже добавлены. Удалить их из этого плейлиста?"
            AppLanguage.EN -> "Playlist \"$playlistTitle\": all selected tracks ($existingStr) are already present. Remove them from this playlist?"
            AppLanguage.ZH_TW -> "播放清單「$playlistTitle」已包含所有選取的曲目（$existingStr）。要從此播放清單移除嗎？"
            AppLanguage.JA -> "プレイリスト「$playlistTitle」には選択したすべての曲（$existingStr）が含まれています。削除しますか？"
            AppLanguage.DE -> "Playlist „$playlistTitle“: Alle ausgewählten Titel ($existingStr) sind bereits vorhanden. Aus dieser Playlist entfernen?"
            AppLanguage.ES -> "Lista «$playlistTitle»: todas las pistas seleccionadas ($existingStr) ya están incluidas. ¿Quitarlas de esta lista?"
            AppLanguage.FR -> "Playlist « $playlistTitle » : tous les titres sélectionnés ($existingStr) sont déjà présents. Les retirer ?"
            AppLanguage.ID -> "Playlist \"$playlistTitle\": semua lagu terpilih ($existingStr) sudah ada. Hapus dari playlist ini?"
            AppLanguage.IT -> "Playlist «$playlistTitle»: tutti i brani selezionati ($existingStr) sono già presenti. Rimuoverli?"
            AppLanguage.PL -> "Playlista „$playlistTitle”: wszystkie wybrane utwory ($existingStr) już na niej są. Usunąć je z tej playlisty?"
            AppLanguage.PT -> "Playlist \"$playlistTitle\": todas as faixas selecionadas ($existingStr) já estão incluídas. Deseja removê-las?"
            AppLanguage.KO -> "'$playlistTitle'에 선택한 모든 곡($existingStr)이 이미 있습니다. 이 플레이리스트에서 제거할까요?"
        }
    }

    val wordSyncedBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Пословная синхронизация"
            AppLanguage.EN -> "Word-Synced"
            AppLanguage.ZH_TW -> "逐字同步"
            AppLanguage.JA -> "単語同期"
            AppLanguage.DE -> "Wort-Synchronisiert"
            AppLanguage.ES -> "Sincronía por palabra"
            AppLanguage.FR -> "Synchro mot à mot"
            AppLanguage.ID -> "Sinkron per Kata"
            AppLanguage.IT -> "Sincronia per parola"
            AppLanguage.PL -> "Synchr. słowo po słowie"
            AppLanguage.PT -> "Sincronia palavra a palavra"
            AppLanguage.KO -> "단어 단위 동기화"
        }

    val lyricsLoadingLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Поиск текста песни…"
            AppLanguage.EN -> "Searching lyrics…"
            AppLanguage.ZH_TW -> "正在搜尋歌詞…"
            AppLanguage.JA -> "歌詞を検索中…"
            AppLanguage.DE -> "Liedtext wird gesucht…"
            AppLanguage.ES -> "Buscando letra…"
            AppLanguage.FR -> "Recherche des paroles…"
            AppLanguage.ID -> "Mencari lirik…"
            AppLanguage.IT -> "Ricerca testo…"
            AppLanguage.PL -> "Szukanie tekstu…"
            AppLanguage.PT -> "Buscando letra…"
            AppLanguage.KO -> "가사 검색 중…"
        }

    val lyricsFindAndDownloadButton: String
        get() = when (language) {
            AppLanguage.RU -> "Найти и загрузить тексты"
            AppLanguage.EN -> "Find and download lyrics"
            AppLanguage.ZH_TW -> "尋找並下載歌詞"
            AppLanguage.JA -> "歌詞を検索してダウンロード"
            AppLanguage.DE -> "Liedtexte suchen und laden"
            AppLanguage.ES -> "Buscar y descargar letras"
            AppLanguage.FR -> "Rechercher et télécharger les paroles"
            AppLanguage.ID -> "Cari dan unduh lirik"
            AppLanguage.IT -> "Trova e scarica i testi"
            AppLanguage.PL -> "Znajdź i pobierz teksty"
            AppLanguage.PT -> "Encontrar e baixar letras"
            AppLanguage.KO -> "가사 찾기 및 다운로드"
        }

    val stopAction: String
        get() = when (language) {
            AppLanguage.RU -> "Остановить"
            AppLanguage.EN -> "Stop"
            AppLanguage.ZH_TW -> "停止"
            AppLanguage.JA -> "停止"
            AppLanguage.DE -> "Stoppen"
            AppLanguage.ES -> "Detener"
            AppLanguage.FR -> "Arrêter"
            AppLanguage.ID -> "Hentikan"
            AppLanguage.IT -> "Ferma"
            AppLanguage.PL -> "Zatrzymaj"
            AppLanguage.PT -> "Parar"
            AppLanguage.KO -> "중지"
        }

    val saveAction: String
        get() = when (language) {
            AppLanguage.RU -> "Сохранить"
            AppLanguage.EN -> "Save"
            AppLanguage.ZH_TW -> "儲存"
            AppLanguage.JA -> "保存"
            AppLanguage.DE -> "Speichern"
            AppLanguage.ES -> "Guardar"
            AppLanguage.FR -> "Enregistrer"
            AppLanguage.ID -> "Simpan"
            AppLanguage.IT -> "Salva"
            AppLanguage.PL -> "Zapisz"
            AppLanguage.PT -> "Salvar"
            AppLanguage.KO -> "저장"
        }

    fun lyricsLiveDownloadStatus(
        checked: Int,
        total: Int,
        loaded: Int,
        notFound: Int,
        failed: Int
    ): String = when (language) {
        AppLanguage.RU -> "Проверено $checked из $total, загружено $loaded, не найдено $notFound, ошибок $failed"
        AppLanguage.EN -> "Checked $checked of $total, downloaded $loaded, not found $notFound, errors $failed"
        AppLanguage.ZH_TW -> "已檢查 $checked / $total，已下載 $loaded，未找到 $notFound，錯誤 $failed"
        AppLanguage.JA -> "確認済み $checked / $total、取得 $loaded、未検出 $notFound、エラー $failed"
        AppLanguage.DE -> "Geprüft $checked von $total, geladen $loaded, nicht gefunden $notFound, Fehler $failed"
        AppLanguage.ES -> "Comprobadas $checked de $total, descargadas $loaded, no encontradas $notFound, errores $failed"
        AppLanguage.FR -> "Vérifiées $checked sur $total, téléchargées $loaded, introuvables $notFound, erreurs $failed"
        AppLanguage.ID -> "Diperiksa $checked dari $total, diunduh $loaded, tidak ditemukan $notFound, kesalahan $failed"
        AppLanguage.IT -> "Verificati $checked su $total, scaricati $loaded, non trovati $notFound, errori $failed"
        AppLanguage.PL -> "Sprawdzono $checked z $total, pobrano $loaded, nie znaleziono $notFound, błędy $failed"
        AppLanguage.PT -> "Verificadas $checked de $total, baixadas $loaded, não encontradas $notFound, erros $failed"
        AppLanguage.KO -> "확인됨 $checked / $total, 다운로드됨 $loaded, 미발견 $notFound, 오류 $failed"
    }

    fun lyricsDownloadCompleteSummary(
        loaded: Int,
        notFound: Int,
        failed: Int
    ): String = when (language) {
        AppLanguage.RU -> "Загружено $loaded, не найдено $notFound, не удалось проверить $failed"
        AppLanguage.EN -> "Downloaded $loaded, not found $notFound, failed to check $failed"
        AppLanguage.ZH_TW -> "已下載 $loaded，未找到 $notFound，無法檢查 $failed"
        AppLanguage.JA -> "取得済み $loaded、未検出 $notFound、確認失敗 $failed"
        AppLanguage.DE -> "Geladen $loaded, nicht gefunden $notFound, Prüfung fehlgeschlagen $failed"
        AppLanguage.ES -> "Descargadas $loaded, no encontradas $notFound, no se pudo comprobar $failed"
        AppLanguage.FR -> "Téléchargées $loaded, introuvables $notFound, échec de vérification $failed"
        AppLanguage.ID -> "Diunduh $loaded, tidak ditemukan $notFound, gagal memeriksa $failed"
        AppLanguage.IT -> "Scaricati $loaded, non trovati $notFound, impossibile verificare $failed"
        AppLanguage.PL -> "Pobrano $loaded, nie znaleziono $notFound, nie udało się sprawdzić $failed"
        AppLanguage.PT -> "Baixadas $loaded, não encontradas $notFound, falha ao verificar $failed"
        AppLanguage.KO -> "다운로드됨 $loaded, 미발견 $notFound, 확인 실패 $failed"
    }

    val retryNotFoundLyricsShortButton: String
        get() = when (language) {
            AppLanguage.RU -> "Повторить для не найденных"
            AppLanguage.EN -> "Retry for not found"
            AppLanguage.ZH_TW -> "重試未找到項目"
            AppLanguage.JA -> "未検出を再試行"
            AppLanguage.DE -> "Für nicht gefundene wiederholen"
            AppLanguage.ES -> "Reintentar no encontradas"
            AppLanguage.FR -> "Réessayer pour les introuvables"
            AppLanguage.ID -> "Coba lagi yang tidak ditemukan"
            AppLanguage.IT -> "Riprova per non trovati"
            AppLanguage.PL -> "Ponów dla nieznalezionych"
            AppLanguage.PT -> "Repetir para não encontradas"
            AppLanguage.KO -> "미발견 항목 재시도"
        }

    val retryFailedLyricsButton: String
        get() = when (language) {
            AppLanguage.RU -> "Повторить для ошибок"
            AppLanguage.EN -> "Retry for errors"
            AppLanguage.ZH_TW -> "重試錯誤項目"
            AppLanguage.JA -> "エラー項目を再試行"
            AppLanguage.DE -> "Für Fehler wiederholen"
            AppLanguage.ES -> "Reintentar errores"
            AppLanguage.FR -> "Réessayer pour les erreurs"
            AppLanguage.ID -> "Coba lagi yang gagal"
            AppLanguage.IT -> "Riprova per errori"
            AppLanguage.PL -> "Ponów dla błędów"
            AppLanguage.PT -> "Repetir para erros"
            AppLanguage.KO -> "오류 항목 재시도"
        }

    val lyricsPreloadWaitingWifi: String
        get() = when (language) {
            AppLanguage.RU -> "Ожидание Wi-Fi…"
            AppLanguage.EN -> "Waiting for Wi-Fi…"
            AppLanguage.ZH_TW -> "正在等待 Wi-Fi…"
            AppLanguage.JA -> "Wi-Fiの接続を待機中…"
            AppLanguage.DE -> "Warten auf WLAN…"
            AppLanguage.ES -> "Esperando conexión Wi-Fi…"
            AppLanguage.FR -> "En attente du Wi-Fi…"
            AppLanguage.ID -> "Menunggu koneksi Wi-Fi…"
            AppLanguage.IT -> "In attesa del Wi-Fi…"
            AppLanguage.PL -> "Oczekiwanie na Wi-Fi…"
            AppLanguage.PT -> "Aguardando conexão Wi-Fi…"
            AppLanguage.KO -> "Wi-Fi 연결 대기 중…"
        }

    val lyricsSearchLogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Журнал поиска текстов"
            AppLanguage.EN -> "Lyrics Search Log"
            AppLanguage.ZH_TW -> "歌詞搜尋日誌"
            AppLanguage.JA -> "歌詞検索ログ"
            AppLanguage.DE -> "Liedtext-Suchprotokoll"
            AppLanguage.ES -> "Registro de búsqueda de letras"
            AppLanguage.FR -> "Journal de recherche des paroles"
            AppLanguage.ID -> "Log Pencarian Lirik"
            AppLanguage.IT -> "Registro ricerca testi"
            AppLanguage.PL -> "Dziennik wyszukiwania tekstów"
            AppLanguage.PT -> "Registo de pesquisa de letras"
            AppLanguage.KO -> "가사 검색 로그"
        }

    val lyricsSearchLogSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Последние 500 обращений к источникам (профиль, код ответа, время, итог)"
            AppLanguage.EN -> "Last 500 provider attempts (profile, HTTP status, elapsed time, outcome)"
            AppLanguage.ZH_TW -> "最近 500 次歌詞來源請求（設定檔、狀態碼、耗時、結果）"
            AppLanguage.JA -> "直近500件の歌詞プロバイダー通信履歴（プロファイル、応答コード、時間、結果）"
            AppLanguage.DE -> "Letzte 500 Quellenabfragen (Profil, Statuscode, Dauer, Ergebnis)"
            AppLanguage.ES -> "Últimos 500 intentos a proveedores (perfil, código HTTP, tiempo, resultado)"
            AppLanguage.FR -> "500 dernières requêtes aux sources (profil, code HTTP, durée, résultat)"
            AppLanguage.ID -> "500 percobaan penyedia terakhir (profil, kode HTTP, durasi, hasil)"
            AppLanguage.IT -> "Ultimi 500 tentativi alle fonti (profilo, codice HTTP, durata, esito)"
            AppLanguage.PL -> "Ostatnie 500 zapytań do źródeł (profil, kod HTTP, czas, wynik)"
            AppLanguage.PT -> "Últimas 500 consultas às fontes (perfil, código HTTP, duração, resultado)"
            AppLanguage.KO -> "최근 500개 가사 출처 요청 기록 (프로필, 응답 코드, 소요 시간, 결과)"
        }

    val copyAction: String
        get() = when (language) {
            AppLanguage.RU -> "Копировать"
            AppLanguage.EN -> "Copy"
            AppLanguage.ZH_TW -> "複製"
            AppLanguage.JA -> "コピー"
            AppLanguage.DE -> "Kopieren"
            AppLanguage.ES -> "Copiar"
            AppLanguage.FR -> "Copier"
            AppLanguage.ID -> "Salin"
            AppLanguage.IT -> "Copia"
            AppLanguage.PL -> "Kopiuj"
            AppLanguage.PT -> "Copiar"
            AppLanguage.KO -> "복사"
        }

    val lyricsLogCopiedToast: String
        get() = when (language) {
            AppLanguage.RU -> "Журнал поиска скопирован в буфер обмена"
            AppLanguage.EN -> "Search log copied to clipboard"
            AppLanguage.ZH_TW -> "搜尋日誌已複製到剪貼簿"
            AppLanguage.JA -> "検索ログをクリップボードにコピーしました"
            AppLanguage.DE -> "Suchprotokoll in die Zwischenablage kopiert"
            AppLanguage.ES -> "Registro de búsqueda copiado al portapapeles"
            AppLanguage.FR -> "Journal de recherche copié dans le presse-papiers"
            AppLanguage.ID -> "Log pencarian disalin ke papan klip"
            AppLanguage.IT -> "Registro di ricerca copiato negli appunti"
            AppLanguage.PL -> "Dziennik wyszukiwania skopiowano do schowka"
            AppLanguage.PT -> "Registo de pesquisa copiado para a área de transferência"
            AppLanguage.KO -> "검색 로그가 클립보드에 복사되었습니다"
        }

    val lyricsLogEmptyText: String
        get() = when (language) {
            AppLanguage.RU -> "Журнал поиска пока пуст"
            AppLanguage.EN -> "Search log is empty"
            AppLanguage.ZH_TW -> "搜尋日誌目前為空"
            AppLanguage.JA -> "検索ログはまだありません"
            AppLanguage.DE -> "Das Suchprotokoll ist noch leer"
            AppLanguage.ES -> "El registro de búsqueda está vacío"
            AppLanguage.FR -> "Le journal de recherche est vide"
            AppLanguage.ID -> "Log pencarian masih kosong"
            AppLanguage.IT -> "Il registro di ricerca è vuoto"
            AppLanguage.PL -> "Dziennik wyszukiwania jest pusty"
            AppLanguage.PT -> "O registo de pesquisa está vazio"
            AppLanguage.KO -> "검색 로그가 비어 있습니다"
        }

    val lyricsCompareProfilesAction: String
        get() = when (language) {
            AppLanguage.RU -> "Сравнить профили (30 треков)"
            AppLanguage.EN -> "Compare profiles (30 tracks)"
            AppLanguage.ZH_TW -> "比較設定檔（30 首曲目）"
            AppLanguage.JA -> "プロファイル比較（30曲）"
            AppLanguage.DE -> "Profile vergleichen (30 Titel)"
            AppLanguage.ES -> "Comparar perfiles (30 pistas)"
            AppLanguage.FR -> "Comparer les profils (30 titres)"
            AppLanguage.ID -> "Bandingkan profil (30 lagu)"
            AppLanguage.IT -> "Confronta profili (30 brani)"
            AppLanguage.PL -> "Porównaj profile (30 utworów)"
            AppLanguage.PT -> "Comparar perfis (30 faixas)"
            AppLanguage.KO -> "프로필 비교 (30곡)"
        }

    val lyricsCompareRunningText: String
        get() = when (language) {
            AppLanguage.RU -> "Сравнение профилей BULK и INTERACTIVE…"
            AppLanguage.EN -> "Comparing BULK and INTERACTIVE profiles…"
            AppLanguage.ZH_TW -> "正在比較 BULK 與 INTERACTIVE 設定檔…"
            AppLanguage.JA -> "BULKとINTERACTIVEプロファイルを比較中…"
            AppLanguage.DE -> "Profile BULK und INTERACTIVE werden verglichen…"
            AppLanguage.ES -> "Comparando perfiles BULK e INTERACTIVE…"
            AppLanguage.FR -> "Comparaison des profils BULK et INTERACTIVE…"
            AppLanguage.ID -> "Membandingkan profil BULK dan INTERACTIVE…"
            AppLanguage.IT -> "Confronto profili BULK e INTERACTIVE…"
            AppLanguage.PL -> "Porównywanie profili BULK i INTERACTIVE…"
            AppLanguage.PT -> "Comparando perfis BULK e INTERACTIVE…"
            AppLanguage.KO -> "BULK 및 INTERACTIVE 프로필 비교 중…"
        }

    fun lyricsCompareResultSummary(total: Int, matched: Int, diffs: Int): String = when (language) {
        AppLanguage.RU -> "Проверено: $total • Совпало: $matched • Расхождений: $diffs"
        AppLanguage.EN -> "Checked: $total • Matched: $matched • Divergences: $diffs"
        AppLanguage.ZH_TW -> "已檢查：$total • 一致：$matched • 差異：$diffs"
        AppLanguage.JA -> "確認: $total • 一致: $matched • 相違: $diffs"
        AppLanguage.DE -> "Geprüft: $total • Gleich: $matched • Abweichungen: $diffs"
        AppLanguage.ES -> "Comprobadas: $total • Coincidentes: $matched • Diferencias: $diffs"
        AppLanguage.FR -> "Vérifiés : $total • Identiques : $matched • Écarts : $diffs"
        AppLanguage.ID -> "Diperiksa: $total • Cocok: $matched • Perbedaan: $diffs"
        AppLanguage.IT -> "Verificati: $total • Coincidenti: $matched • Differenze: $diffs"
        AppLanguage.PL -> "Sprawdzono: $total • Zgodne: $matched • Różnice: $diffs"
        AppLanguage.PT -> "Verificadas: $total • Iguais: $matched • Divergências: $diffs"
        AppLanguage.KO -> "확인: $total • 일치: $matched • 차이: $diffs"
    }

    val lanCacheFolderName: String
        get() = when (language) {
            AppLanguage.RU -> "Сессия Вместе (Кэш)"
            AppLanguage.ZH_TW -> "一起聽工作階段（快取）"
            AppLanguage.JA -> "一緒に聴くセッション（キャッシュ）"
            AppLanguage.DE -> "Listen-Together-Sitzung (Cache)"
            AppLanguage.ES -> "Sesión Escuchar juntos (Caché)"
            AppLanguage.FR -> "Session Écouter ensemble (Cache)"
            AppLanguage.ID -> "Sesi Dengar Bersama (Cache)"
            AppLanguage.IT -> "Sessione Ascolta insieme (Cache)"
            AppLanguage.PL -> "Sesja Słuchaj razem (Pamięć podręczna)"
            AppLanguage.PT -> "Sessão Ouvir juntos (Cache)"
            AppLanguage.KO -> "함께 듣기 세션 (캐시)"
            AppLanguage.EN -> "Listen Together Session (Cache)"
        }

    fun formatMinutesSeconds(minutes: Long, seconds: Long): String = when (language) {
        AppLanguage.RU -> "$minutes мин $seconds сек"
        AppLanguage.ZH_TW -> "$minutes 分 $seconds 秒"
        AppLanguage.JA -> "${minutes}分 ${seconds}秒"
        AppLanguage.DE -> "$minutes Min. $seconds Sek."
        AppLanguage.ES -> "$minutes min $seconds s"
        AppLanguage.FR -> "$minutes min $seconds s"
        AppLanguage.ID -> "$minutes mnt $seconds dtk"
        AppLanguage.IT -> "$minutes min $seconds s"
        AppLanguage.PL -> "$minutes min $seconds s"
        AppLanguage.PT -> "$minutes min $seconds s"
        AppLanguage.KO -> "${minutes}분 ${seconds}초"
        AppLanguage.EN -> "${minutes}m ${seconds}s"
    }

    fun formatCompactDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return when {
            hours > 0 -> when (language) {
                AppLanguage.RU -> "${hours}ч ${minutes}м"
                AppLanguage.ZH_TW -> "${hours}小時 ${minutes}分"
                AppLanguage.JA -> "${hours}時間${minutes}分"
                AppLanguage.KO -> "${hours}시간 ${minutes}분"
                else -> "${hours}h ${minutes}m"
            }
            minutes > 0 -> when (language) {
                AppLanguage.RU -> "${minutes}м ${seconds}с"
                AppLanguage.ZH_TW -> "${minutes}分 ${seconds}秒"
                AppLanguage.JA -> "${minutes}分${seconds}秒"
                AppLanguage.KO -> "${minutes}분 ${seconds}초"
                else -> "${minutes}m ${seconds}s"
            }
            else -> formatSeconds(seconds.toInt())
        }
    }

    val openShortButton: String
        get() = when (language) {
            AppLanguage.RU -> "Открыть"
            AppLanguage.ZH_TW -> "開啟"
            AppLanguage.JA -> "開く"
            AppLanguage.DE -> "Öffnen"
            AppLanguage.ES -> "Abrir"
            AppLanguage.FR -> "Ouvrir"
            AppLanguage.ID -> "Buka"
            AppLanguage.IT -> "Apri"
            AppLanguage.PL -> "Otwórz"
            AppLanguage.PT -> "Abrir"
            AppLanguage.KO -> "열기"
            AppLanguage.EN -> "Open"
        }

    val languageSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выберите язык интерфейса приложения"
            AppLanguage.ZH_TW -> "選擇應用程式介面語言"
            AppLanguage.JA -> "アプリのインターフェース言語を選択"
            AppLanguage.DE -> "Sprache der Benutzeroberfläche wählen"
            AppLanguage.ES -> "Selecciona el idioma de la interfaz"
            AppLanguage.FR -> "Choisissez la langue de l'interface"
            AppLanguage.ID -> "Pilih bahasa antarmuka aplikasi"
            AppLanguage.IT -> "Scegli la lingua dell'interfaccia"
            AppLanguage.PL -> "Wybierz język interfejsu aplikacji"
            AppLanguage.PT -> "Escolha o idioma da interface"
            AppLanguage.KO -> "앱 인터페이스 언어 선택"
            AppLanguage.EN -> "Select the application interface language"
        }

    val sortSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Порядок отображения элементов во всех вкладках"
            AppLanguage.ZH_TW -> "所有分頁中項目的顯示順序"
            AppLanguage.JA -> "すべてのタブでの項目の表示順"
            AppLanguage.DE -> "Anzeigereihenfolge in allen Tabs"
            AppLanguage.ES -> "Orden de visualización en todas las pestañas"
            AppLanguage.FR -> "Ordre d'affichage dans tous les onglets"
            AppLanguage.ID -> "Urutan tampilan item di semua tab"
            AppLanguage.IT -> "Ordine di visualizzazione in tutte le schede"
            AppLanguage.PL -> "Kolejność wyświetlania we wszystkich kartach"
            AppLanguage.PT -> "Ordem de exibição em todas as abas"
            AppLanguage.KO -> "모든 탭의 항목 표시 순서"
            AppLanguage.EN -> "Display order of items across all tabs"
        }

    val lyricsSavedLocallyLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Сохранено локально"
            AppLanguage.ZH_TW -> "已儲存在本機"
            AppLanguage.JA -> "ローカルに保存済み"
            AppLanguage.DE -> "Lokal gespeichert"
            AppLanguage.ES -> "Guardado localmente"
            AppLanguage.FR -> "Enregistré localement"
            AppLanguage.ID -> "Disimpan secara lokal"
            AppLanguage.IT -> "Salvato localmente"
            AppLanguage.PL -> "Zapisano lokalnie"
            AppLanguage.PT -> "Salvo localmente"
            AppLanguage.KO -> "로컬에 저장됨"
            AppLanguage.EN -> "Saved locally"
        }

    fun lyricsSavedCountOfTotal(cached: Int, total: Int): String = when (language) {
        AppLanguage.RU -> "$cached из ${formatTracksCount(total)}"
        AppLanguage.ZH_TW -> "$cached / ${formatTracksCount(total)}"
        AppLanguage.JA -> "$cached / ${formatTracksCount(total)}"
        AppLanguage.DE -> "$cached von ${formatTracksCount(total)}"
        AppLanguage.ES -> "$cached de ${formatTracksCount(total)}"
        AppLanguage.FR -> "$cached sur ${formatTracksCount(total)}"
        AppLanguage.ID -> "$cached dari ${formatTracksCount(total)}"
        AppLanguage.IT -> "$cached su ${formatTracksCount(total)}"
        AppLanguage.PL -> "$cached z ${formatTracksCount(total)}"
        AppLanguage.PT -> "$cached de ${formatTracksCount(total)}"
        AppLanguage.KO -> "${formatTracksCount(total)} 중 $cached"
        AppLanguage.EN -> "$cached of ${formatTracksCount(total)}"
    }

    val interfaceSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Как открывать альбомы и плейлисты при нажатии"
            AppLanguage.ZH_TW -> "點選專輯與播放清單時的開啟方式"
            AppLanguage.JA -> "アルバムとプレイリストをタップしたときの開き方"
            AppLanguage.DE -> "Wie Alben und Playlists beim Tippen geöffnet werden"
            AppLanguage.ES -> "Cómo abrir álbumes y listas al tocar"
            AppLanguage.FR -> "Comment ouvrir les albums et playlists au toucher"
            AppLanguage.ID -> "Cara membuka album dan playlist saat diketuk"
            AppLanguage.IT -> "Come aprire album e playlist al tocco"
            AppLanguage.PL -> "Sposób otwierania albumów i playlist po dotknięciu"
            AppLanguage.PT -> "Como abrir álbuns e playlists ao tocar"
            AppLanguage.KO -> "앨범 및 플레이리스트 탭 시 열기 방식"
            AppLanguage.EN -> "How albums and playlists open when tapped"
        }

    val openModeFullScreenTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Отдельный экран (по умолчанию)"
            AppLanguage.ZH_TW -> "獨立畫面（預設）"
            AppLanguage.JA -> "個別画面（デフォルト）"
            AppLanguage.DE -> "Eigener Bildschirm (Standard)"
            AppLanguage.ES -> "Pantalla completa (predeterminado)"
            AppLanguage.FR -> "Écran dédié (par défaut)"
            AppLanguage.ID -> "Layar penuh (default)"
            AppLanguage.IT -> "Schermata dedicata (predefinito)"
            AppLanguage.PL -> "Osobny ekran (domyślnie)"
            AppLanguage.PT -> "Tela dedicada (padrão)"
            AppLanguage.KO -> "별도 화면 (기본값)"
            AppLanguage.EN -> "Dedicated screen (default)"
        }

    val openModeFullScreenDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Крупная обложка, кнопки «Слушать» и «Перемешать», полный список треков"
            AppLanguage.ZH_TW -> "大型封面、播放與隨機按鈕、完整曲目列表"
            AppLanguage.JA -> "大きなカバー、再生・シャッフルボタン、全曲リスト"
            AppLanguage.DE -> "Großes Cover, Abspielen- & Zufallstasten, vollständige Titelliste"
            AppLanguage.ES -> "Portada grande, botones Reproducir y Aleatorio, lista completa"
            AppLanguage.FR -> "Grande pochette, boutons Lire et Aléatoire, liste complète"
            AppLanguage.ID -> "Sampul besar, tombol Putar & Acak, daftar lagu lengkap"
            AppLanguage.IT -> "Copertina grande, pulsanti Riproduci e Casuale, elenco completo"
            AppLanguage.PL -> "Duża okładka, przyciski Odtwórz i Losowo, pełna lista utworów"
            AppLanguage.PT -> "Capa grande, botões Reproduzir e Aleatório, lista completa"
            AppLanguage.KO -> "큰 커버, 재생 및 셔플 버튼, 전체 트랙 목록"
            AppLanguage.EN -> "Large cover art, Play and Shuffle buttons, full track list"
        }

    val openModeInlineTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Развернуть в списке"
            AppLanguage.ZH_TW -> "在列表中展開"
            AppLanguage.JA -> "リスト内で展開"
            AppLanguage.DE -> "In der Liste ausklappen"
            AppLanguage.ES -> "Expandir en la lista"
            AppLanguage.FR -> "Déplier dans la liste"
            AppLanguage.ID -> "Bentangkan di dalam daftar"
            AppLanguage.IT -> "Espandi nell'elenco"
            AppLanguage.PL -> "Rozwiń na liście"
            AppLanguage.PT -> "Expandir na lista"
            AppLanguage.KO -> "목록에서 펼치기"
            AppLanguage.EN -> "Expand inline in list"
        }

    val openModeInlineDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Плавное раскрытие большой квадратной карточки прямо внутри вкладки"
            AppLanguage.ZH_TW -> "直接在分頁內流暢展開大型方形卡片"
            AppLanguage.JA -> "タブ内で直接大きな正方形カードをスムーズに展開"
            AppLanguage.DE -> "Sanftes Ausklappen einer großen quadratischen Karte direkt im Tab"
            AppLanguage.ES -> "Despliegue suave de una tarjeta cuadrada directamente en la pestaña"
            AppLanguage.FR -> "Ouverture fluide d'une grande carte carrée directement dans l'onglet"
            AppLanguage.ID -> "Membuka kartu persegi besar dengan mulus langsung di dalam tab"
            AppLanguage.IT -> "Apertura fluida di una scheda quadrata direttamente nella scheda"
            AppLanguage.PL -> "Płynne rozwijanie dużej kwadratowej karty bezpośrednio w karcie"
            AppLanguage.PT -> "Abertura suave de um cartão quadrado diretamente na aba"
            AppLanguage.KO -> "탭 안에서 큰 정사각형 카드를 부드럽게 펼침"
            AppLanguage.EN -> "Smoothly expand a square card directly inside the current tab"
        }

    val foldersSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "В библиотеке, альбомах и плейлистах отображаются только треки из отмеченных папок"
            AppLanguage.ZH_TW -> "媒體庫、專輯和播放清單中僅顯示所選資料夾中的曲目"
            AppLanguage.JA -> "ライブラリ、アルバム、プレイリストには選択したフォルダの曲のみ表示されます"
            AppLanguage.DE -> "In Bibliothek, Alben und Playlists werden nur Titel aus ausgewählten Ordnern angezeigt"
            AppLanguage.ES -> "En la biblioteca, álbumes y listas solo se muestran pistas de las carpetas marcadas"
            AppLanguage.FR -> "Seuls les titres des dossiers cochés s'affichent dans la bibliothèque"
            AppLanguage.ID -> "Hanya lagu dari folder yang dicentang yang ditampilkan di pustaka"
            AppLanguage.IT -> "Nella libreria vengono mostrati solo i brani delle cartelle selezionate"
            AppLanguage.PL -> "W bibliotece widoczne są tylko utwory z zaznaczonych folderów"
            AppLanguage.PT -> "Apenas faixas das pastas marcadas são exibidas na biblioteca"
            AppLanguage.KO -> "선택된 폴더의 곡만 라이브러리, 앨범 및 플레이리스트에 표시됩니다"
            AppLanguage.EN -> "Only tracks from checked folders appear in library, albums, and playlists"
        }

    val inFavoritesLabel: String
        get() = when (language) {
            AppLanguage.RU -> "В избранном"
            AppLanguage.ZH_TW -> "已收藏"
            AppLanguage.JA -> "お気に入り登録済み"
            AppLanguage.DE -> "In Favoriten"
            AppLanguage.ES -> "En favoritos"
            AppLanguage.FR -> "Dans les favoris"
            AppLanguage.ID -> "Di favorit"
            AppLanguage.IT -> "Nei preferiti"
            AppLanguage.PL -> "W ulubionych"
            AppLanguage.PT -> "Nos favoritos"
            AppLanguage.KO -> "즐겨찾기에 추가됨"
            AppLanguage.EN -> "In Favorites"
        }

    val addToFavoritesLabel: String
        get() = when (language) {
            AppLanguage.RU -> "В избранное"
            AppLanguage.ZH_TW -> "加入最愛"
            AppLanguage.JA -> "お気に入りに追加"
            AppLanguage.DE -> "Zu Favoriten"
            AppLanguage.ES -> "Añadir a favoritos"
            AppLanguage.FR -> "Ajouter aux favoris"
            AppLanguage.ID -> "Tambah ke favorit"
            AppLanguage.IT -> "Aggiungi ai preferiti"
            AppLanguage.PL -> "Dodaj do ulubionych"
            AppLanguage.PT -> "Adicionar aos favoritos"
            AppLanguage.KO -> "즐겨찾기에 추가"
            AppLanguage.EN -> "Add to Favorites"
        }

    val favoriteStarBadge: String
        get() = "★ $favoriteLabel"

    val optionsLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Опции"
            AppLanguage.ZH_TW -> "選項"
            AppLanguage.JA -> "オプション"
            AppLanguage.DE -> "Optionen"
            AppLanguage.ES -> "Opciones"
            AppLanguage.FR -> "Options"
            AppLanguage.ID -> "Opsi"
            AppLanguage.IT -> "Opzioni"
            AppLanguage.PL -> "Opcje"
            AppLanguage.PT -> "Opções"
            AppLanguage.KO -> "옵션"
            AppLanguage.EN -> "Options"
        }

    val emptyListTracksText: String
        get() = when (language) {
            AppLanguage.RU -> "В этом списке пока нет треков"
            AppLanguage.ZH_TW -> "此列表中尚無曲目"
            AppLanguage.JA -> "このリストにはまだ曲がありません"
            AppLanguage.DE -> "Noch keine Titel in dieser Liste"
            AppLanguage.ES -> "Aún no hay pistas en esta lista"
            AppLanguage.FR -> "Aucun titre dans cette liste pour le moment"
            AppLanguage.ID -> "Belum ada lagu dalam daftar ini"
            AppLanguage.IT -> "Nessun brano in questo elenco"
            AppLanguage.PL -> "Brak utworów na tej liście"
            AppLanguage.PT -> "Ainda não há faixas nesta lista"
            AppLanguage.KO -> "이 목록에 아직 트랙이 없습니다"
            AppLanguage.EN -> "No tracks in this list yet"
        }

    val emptyPlaylistTracksText: String
        get() = when (language) {
            AppLanguage.RU -> "В этом плейлисте пока нет треков"
            AppLanguage.ZH_TW -> "此播放清單中尚無曲目"
            AppLanguage.JA -> "このプレイリストにはまだ曲がありません"
            AppLanguage.DE -> "Noch keine Titel in dieser Playlist"
            AppLanguage.ES -> "Aún no hay pistas en esta lista de reproducción"
            AppLanguage.FR -> "Aucun titre dans cette playlist pour le moment"
            AppLanguage.ID -> "Belum ada lagu di playlist ini"
            AppLanguage.IT -> "Nessun brano in questa playlist"
            AppLanguage.PL -> "W tej playliście nie ma jeszcze utworów"
            AppLanguage.PT -> "Ainda não há faixas nesta playlist"
            AppLanguage.KO -> "이 플레이리스트에 아직 트랙이 없습니다"
            AppLanguage.EN -> "No tracks in this playlist yet"
        }

    val infoShortLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Инфо"
            AppLanguage.ZH_TW -> "資訊"
            AppLanguage.JA -> "情報"
            AppLanguage.DE -> "Info"
            AppLanguage.ES -> "Info"
            AppLanguage.FR -> "Infos"
            AppLanguage.ID -> "Info"
            AppLanguage.IT -> "Info"
            AppLanguage.PL -> "Info"
            AppLanguage.PT -> "Info"
            AppLanguage.KO -> "정보"
            AppLanguage.EN -> "Info"
        }

    val selectShortLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Выбрать"
            AppLanguage.ZH_TW -> "選取"
            AppLanguage.JA -> "選択"
            AppLanguage.DE -> "Auswählen"
            AppLanguage.ES -> "Seleccionar"
            AppLanguage.FR -> "Sélectionner"
            AppLanguage.ID -> "Pilih"
            AppLanguage.IT -> "Seleziona"
            AppLanguage.PL -> "Wybierz"
            AppLanguage.PT -> "Selecionar"
            AppLanguage.KO -> "선택"
            AppLanguage.EN -> "Select"
        }

    val toPlaylistShortLabel: String
        get() = when (language) {
            AppLanguage.RU -> "В плейлист"
            AppLanguage.ZH_TW -> "加入清單"
            AppLanguage.JA -> "リストへ"
            AppLanguage.DE -> "Zur Playlist"
            AppLanguage.ES -> "A la lista"
            AppLanguage.FR -> "Vers playlist"
            AppLanguage.ID -> "Ke playlist"
            AppLanguage.IT -> "Alla playlist"
            AppLanguage.PL -> "Do playlisty"
            AppLanguage.PT -> "Para playlist"
            AppLanguage.KO -> "플레이리스트에"
            AppLanguage.EN -> "To playlist"
        }

    val changeCoverLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить обложку"
            AppLanguage.ZH_TW -> "更換封面"
            AppLanguage.JA -> "カバーを変更"
            AppLanguage.DE -> "Cover ändern"
            AppLanguage.ES -> "Cambiar portada"
            AppLanguage.FR -> "Changer la pochette"
            AppLanguage.ID -> "Ubah sampul"
            AppLanguage.IT -> "Cambia copertina"
            AppLanguage.PL -> "Zmień okładkę"
            AppLanguage.PT -> "Alterar capa"
            AppLanguage.KO -> "커버 변경"
            AppLanguage.EN -> "Change cover"
        }

    val deletePlaylistLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Удалить плейлист"
            AppLanguage.ZH_TW -> "刪除播放清單"
            AppLanguage.JA -> "プレイリストを削除"
            AppLanguage.DE -> "Playlist löschen"
            AppLanguage.ES -> "Eliminar lista"
            AppLanguage.FR -> "Supprimer la playlist"
            AppLanguage.ID -> "Hapus playlist"
            AppLanguage.IT -> "Elimina playlist"
            AppLanguage.PL -> "Usuń playlistę"
            AppLanguage.PT -> "Excluir playlist"
            AppLanguage.KO -> "플레이리스트 삭제"
            AppLanguage.EN -> "Delete playlist"
        }

    val searchPhotoOnlineLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Найти фото в сети (несколько источников)"
            AppLanguage.ZH_TW -> "在網路上搜尋照片（多個來源）"
            AppLanguage.JA -> "オンラインで写真を検索（複数ソース）"
            AppLanguage.DE -> "Foto online suchen (mehrere Quellen)"
            AppLanguage.ES -> "Buscar foto en línea (múltiples fuentes)"
            AppLanguage.FR -> "Chercher une photo en ligne (multi-sources)"
            AppLanguage.ID -> "Cari foto online (banyak sumber)"
            AppLanguage.IT -> "Cerca foto online (più fonti)"
            AppLanguage.PL -> "Szukaj zdjęcia w sieci (wiele źródeł)"
            AppLanguage.PT -> "Buscar foto online (várias fontes)"
            AppLanguage.KO -> "온라인에서 사진 검색 (다중 소스)"
            AppLanguage.EN -> "Find photo online (multiple sources)"
        }

    val pickPhotoGalleryLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Выбрать фото из галереи"
            AppLanguage.ZH_TW -> "從相簿選擇照片"
            AppLanguage.JA -> "ギャラリーから写真を選択"
            AppLanguage.DE -> "Foto aus Galerie wählen"
            AppLanguage.ES -> "Elegir foto de la galería"
            AppLanguage.FR -> "Choisir une photo de la galerie"
            AppLanguage.ID -> "Pilih foto dari galeri"
            AppLanguage.IT -> "Scegli foto dalla galleria"
            AppLanguage.PL -> "Wybierz zdjęcie z galerii"
            AppLanguage.PT -> "Escolher foto da galeria"
            AppLanguage.KO -> "갤러리에서 사진 선택"
            AppLanguage.EN -> "Choose photo from gallery"
        }

    val selectTracksMenuLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Выбрать треки"
            AppLanguage.ZH_TW -> "選取曲目"
            AppLanguage.JA -> "曲を選択"
            AppLanguage.DE -> "Titel auswählen"
            AppLanguage.ES -> "Seleccionar pistas"
            AppLanguage.FR -> "Sélectionner des titres"
            AppLanguage.ID -> "Pilih lagu"
            AppLanguage.IT -> "Seleziona brani"
            AppLanguage.PL -> "Wybierz utwory"
            AppLanguage.PT -> "Selecionar faixas"
            AppLanguage.KO -> "트랙 선택"
            AppLanguage.EN -> "Select tracks"
        }

    val customPlaylistBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Пользовательский плейлист"
            AppLanguage.ZH_TW -> "自訂播放清單"
            AppLanguage.JA -> "カスタムプレイリスト"
            AppLanguage.DE -> "Eigene Playlist"
            AppLanguage.ES -> "Lista personalizada"
            AppLanguage.FR -> "Playlist personnalisée"
            AppLanguage.ID -> "Playlist kustom"
            AppLanguage.IT -> "Playlist personalizzata"
            AppLanguage.PL -> "Własna playlista"
            AppLanguage.PT -> "Playlist personalizada"
            AppLanguage.KO -> "사용자 지정 플레이리스트"
            AppLanguage.EN -> "Custom playlist"
        }

    val scrollToTopLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Наверх"
            AppLanguage.ZH_TW -> "回到頂部"
            AppLanguage.JA -> "トップへ戻る"
            AppLanguage.DE -> "Nach oben"
            AppLanguage.ES -> "Ir arriba"
            AppLanguage.FR -> "Haut de page"
            AppLanguage.ID -> "Ke atas"
            AppLanguage.IT -> "Torna su"
            AppLanguage.PL -> "Do góry"
            AppLanguage.PT -> "Topo"
            AppLanguage.KO -> "맨 위로"
            AppLanguage.EN -> "Scroll to top"
        }

    val emptyLibraryTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Треки не найдены"
            AppLanguage.ZH_TW -> "找不到曲目"
            AppLanguage.JA -> "曲が見つかりません"
            AppLanguage.DE -> "Keine Titel gefunden"
            AppLanguage.ES -> "No se encontraron pistas"
            AppLanguage.FR -> "Aucun titre trouvé"
            AppLanguage.ID -> "Lagu tidak ditemukan"
            AppLanguage.IT -> "Nessun brano trovato"
            AppLanguage.PL -> "Nie znaleziono utworów"
            AppLanguage.PT -> "Nenhuma faixa encontrada"
            AppLanguage.KO -> "트랙을 찾을 수 없음"
            AppLanguage.EN -> "No tracks found"
        }

    val emptyLibrarySubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "На вашем устройстве нет сохраненных аудиофайлов, либо они короче выбранного порога длительности."
            AppLanguage.ZH_TW -> "您的裝置上沒有已儲存的音訊檔案，或檔案長度短於所選的持續時間門檻。"
            AppLanguage.JA -> "デバイスに保存された音声ファイルがないか、設定された最小再生時間より短いです。"
            AppLanguage.DE -> "Auf Ihrem Gerät sind keine Audiodateien gespeichert oder sie sind kürzer als die Mindestdauer."
            AppLanguage.ES -> "No hay archivos de audio guardados en tu dispositivo o son más cortos que la duración mínima."
            AppLanguage.FR -> "Aucun fichier audio sur votre appareil ou leur durée est inférieure au seuil choisi."
            AppLanguage.ID -> "Tidak ada file audio di perangkat Anda, atau durasinya lebih pendek dari batas minimum."
            AppLanguage.IT -> "Non ci sono file audio salvati sul dispositivo o sono più brevi della durata minima selezionata."
            AppLanguage.PL -> "Na urządzeniu nie ma zapisanych plików audio lub są krótsze niż wybrany próg czasu trwania."
            AppLanguage.PT -> "Não há arquivos de áudio no dispositivo ou eles são mais curtos que a duração mínima selecionada."
            AppLanguage.KO -> "기기에 저장된 오디오 파일이 없거나 선택한 최소 길이보다 짧습니다."
            AppLanguage.EN -> "No saved audio files were found on your device, or they are shorter than the selected duration threshold."
        }

    val permissionAudioTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Доступ к аудиофайлам"
            AppLanguage.ZH_TW -> "音訊檔案存取權限"
            AppLanguage.JA -> "オーディオファイルへのアクセス"
            AppLanguage.DE -> "Zugriff auf Audiodateien"
            AppLanguage.ES -> "Acceso a archivos de audio"
            AppLanguage.FR -> "Accès aux fichiers audio"
            AppLanguage.ID -> "Akses ke file audio"
            AppLanguage.IT -> "Accesso ai file audio"
            AppLanguage.PL -> "Dostęp do plików audio"
            AppLanguage.PT -> "Acesso a arquivos de áudio"
            AppLanguage.KO -> "오디오 파일 접근 권한"
            AppLanguage.EN -> "Audio files access"
        }

    val permissionAudioSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Чтобы найти и воспроизвести вашу локальную музыку на устройстве, приложению требуется разрешение."
            AppLanguage.ZH_TW -> "應用程式需要權限才能在您的裝置上尋找並播放本機音樂。"
            AppLanguage.JA -> "デバイス内のローカル音楽を検索して再生するには権限が必要です。"
            AppLanguage.DE -> "Die App benötigt eine Berechtigung, um Ihre lokale Musik auf dem Gerät zu finden und abzuspielen."
            AppLanguage.ES -> "La aplicación necesita permiso para encontrar y reproducir tu música local en el dispositivo."
            AppLanguage.FR -> "L'application a besoin d'une autorisation pour trouver et lire votre musique locale."
            AppLanguage.ID -> "Aplikasi memerlukan izin untuk menemukan dan memutar musik lokal di perangkat Anda."
            AppLanguage.IT -> "L'app richiede l'autorizzazione per trovare e riprodurre la tua musica locale sul dispositivo."
            AppLanguage.PL -> "Aplikacja potrzebuje uprawnień, aby znaleźć i odtworzyć lokalną muzykę na urządzeniu."
            AppLanguage.PT -> "O aplicativo precisa de permissão para encontrar e reproduzir suas músicas locais no dispositivo."
            AppLanguage.KO -> "기기에 저장된 로컬 음악을 찾고 재생하려면 권한이 필요합니다."
            AppLanguage.EN -> "The app needs permission to find and play your local music on this device."
        }

    fun formatTracks(count: Int): String = tracksPlurals.format(language, count)
    fun formatAlbums(count: Int): String = albumsPlurals.format(language, count)
    fun formatArtists(count: Int): String = artistsPlurals.format(language, count)
    fun formatPlaylists(count: Int): String = playlistsPlurals.format(language, count)
    fun formatSeconds(count: Int): String = secondsPlurals.format(language, count)
    fun formatMinutes(count: Int): String = minutesPlurals.format(language, count)
    fun formatDays(count: Int): String = daysPlurals.format(language, count)
    fun formatFiles(count: Int): String = filesPlurals.format(language, count)
    fun formatPeers(count: Int): String = peersPlurals.format(language, count)
    fun formatMegabytes(mb: Int): String = formatMegabytes(mb.toString())

    val collapseAction: String get() = collapsePlayer
    val playAction: String get() = playLabel
    val playAllAction: String get() = playLabel
    val shuffleAction: String get() = shuffleMusic
    val singleLabel: String get() = singleTypeLabel
    val albumLabel: String get() = albumTypeLabel
    val selectAllAction: String get() = selectAll
    val resetAction: String get() = reset
    val preloadLyricsHint: String
        get() = when (language) {
            AppLanguage.RU -> "Загрузка и хранение синхронизированных и обычных текстов"
            AppLanguage.EN -> "Download and store synced and plain lyrics for local playback"
            AppLanguage.ZH_TW -> "下載並儲存同步與一般歌詞供本機使用"
            AppLanguage.JA -> "同期歌詞と通常歌詞をローカルに保存・管理"
            AppLanguage.DE -> "Synchrone und einfache Liedtexte für lokale Nutzung speichern"
            AppLanguage.ES -> "Descargar y guardar letras sincronizadas y normales"
            AppLanguage.FR -> "Télécharger et enregistrer les paroles synchronisées et simples"
            AppLanguage.ID -> "Unduh & simpan lirik sinkron dan teks biasa"
            AppLanguage.IT -> "Scarica e salva testi sincronizzati e semplici"
            AppLanguage.PL -> "Pobieranie i przechowywanie tekstów zsynchronizowanych i zwykłych"
            AppLanguage.PT -> "Baixar e salvar letras sincronizadas e simples"
            AppLanguage.KO -> "동기화 가사 및 일반 가사를 로컬에 저장 및 관리"
        }
    val clearLyricsCache: String get() = lyricsClearCacheButton
    val createPlaylistTitle: String get() = createNewPlaylist
    val newPlaylistDefaultName: String get() = untitledPlaylistName
    val addToPlaylistAction: String get() = addToPlaylistTitle
    val favoritesPlaylistTitle: String get() = favoriteLabel
    val lanSheetTitle: String get() = listenTogether
    val lanTrackBroadcastTitle: String get() = notifLanSharedTrackAdded()
    val notifLanCacheClearedTitle: String get() = notifLanCacheCleared()
    val queueSheetTitle: String get() = queueLabel
    val queueRemoveTrack: String get() = removeShort
    val statsToday: String get() = statsPeriodLabel(StatsPeriod.TODAY)
    val statsAllTime: String get() = statsPeriodLabel(StatsPeriod.ALL_TIME)

    val noPhotosFoundOnlineTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Фотографии не найдены"
            AppLanguage.EN -> "No photos found"
            AppLanguage.ZH_TW -> "找不到照片"
            AppLanguage.JA -> "写真が見つかりません"
            AppLanguage.DE -> "Keine Fotos gefunden"
            AppLanguage.ES -> "No se encontraron fotos"
            AppLanguage.FR -> "Aucune photo trouvée"
            AppLanguage.ID -> "Foto tidak ditemukan"
            AppLanguage.IT -> "Nessuna foto trovata"
            AppLanguage.PL -> "Nie znaleziono zdjęć"
            AppLanguage.PT -> "Nenhuma foto encontrada"
            AppLanguage.KO -> "사진을 찾을 수 없음"
        }

    val lanHostSuffix: String
        get() = when (language) {
            AppLanguage.RU -> "(Хост)"
            AppLanguage.EN -> "(Host)"
            AppLanguage.ZH_TW -> "（主機）"
            AppLanguage.JA -> "（ホスト）"
            AppLanguage.DE -> "(Host)"
            AppLanguage.ES -> "(Anfitrión)"
            AppLanguage.FR -> "(Hôte)"
            AppLanguage.ID -> "(Host)"
            AppLanguage.IT -> "(Host)"
            AppLanguage.PL -> "(Host)"
            AppLanguage.PT -> "(Host)"
            AppLanguage.KO -> "(호스트)"
        }

    val lanInvalidCodeTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Некорректный код комнаты"
            AppLanguage.EN -> "Invalid room code"
            AppLanguage.ZH_TW -> "無效的房間代碼"
            AppLanguage.JA -> "無効なルームコード"
            AppLanguage.DE -> "Ungültiger Raumcode"
            AppLanguage.ES -> "Código de sala no válido"
            AppLanguage.FR -> "Code de salon invalide"
            AppLanguage.ID -> "Kode ruangan tidak valid"
            AppLanguage.IT -> "Codice stanza non valido"
            AppLanguage.PL -> "Nieprawidłowy kod pokoju"
            AppLanguage.PT -> "Código de sala inválido"
            AppLanguage.KO -> "유효하지 않은 방 코드"
        }

    val lanInvalidCodeSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Введите 6-значный код или IP-адрес хоста"
            AppLanguage.EN -> "Enter the 6-character room code or host IP address"
            AppLanguage.ZH_TW -> "請輸入 6 位房間代碼或主機 IP 位址"
            AppLanguage.JA -> "6桁のルームコードまたはホストIPを入力してください"
            AppLanguage.DE -> "6-stelligen Raumcode oder Host-IP eingeben"
            AppLanguage.ES -> "Introduce el código de 6 caracteres o la IP del anfitrión"
            AppLanguage.FR -> "Saisissez le code à 6 caractères ou l'IP de l'hôte"
            AppLanguage.ID -> "Masukkan kode 6 karakter atau alamat IP host"
            AppLanguage.IT -> "Inserisci il codice a 6 caratteri o l'IP dell'host"
            AppLanguage.PL -> "Wpisz 6-znakowy kod pokoju lub adres IP hosta"
            AppLanguage.PT -> "Digite o código de 6 caracteres ou o IP do host"
            AppLanguage.KO -> "6자리 방 코드 또는 호스트 IP 주소를 입력하세요"
        }

    fun lanHostDeviceName(ip: String): String = when (language) {
        AppLanguage.RU -> "Хост ($ip)"
        AppLanguage.ZH_TW -> "主機 ($ip)"
        AppLanguage.JA -> "ホスト ($ip)"
        AppLanguage.ES -> "Anfitrión ($ip)"
        AppLanguage.FR -> "Hôte ($ip)"
        AppLanguage.KO -> "호스트 ($ip)"
        else -> "Host ($ip)"
    }

    fun lanPeerDefaultName(ip: String): String = when (language) {
        AppLanguage.RU -> "Участник ($ip)"
        AppLanguage.ZH_TW -> "成員 ($ip)"
        AppLanguage.JA -> "メンバー ($ip)"
        AppLanguage.DE -> "Teilnehmer ($ip)"
        AppLanguage.ES -> "Participante ($ip)"
        AppLanguage.FR -> "Participant ($ip)"
        AppLanguage.ID -> "Anggota ($ip)"
        AppLanguage.IT -> "Partecipante ($ip)"
        AppLanguage.PL -> "Uczestnik ($ip)"
        AppLanguage.PT -> "Participante ($ip)"
        AppLanguage.KO -> "참여자 ($ip)"
        AppLanguage.EN -> "Peer ($ip)"
    }

    fun lanAutoCleanupNote(evictedCount: Int): String {
        val filesStr = formatFiles(evictedCount)
        return when (language) {
            AppLanguage.RU -> "Автоочистка (<100 МБ свободно): удалено $filesStr"
            AppLanguage.ZH_TW -> "自動清理（剩餘 <100 MB）：已刪除 $filesStr"
            AppLanguage.JA -> "自動整理（空き <100 MB）: $filesStr を削除"
            AppLanguage.DE -> "Auto-Bereinigung (<100 MB frei): $filesStr gelöscht"
            AppLanguage.ES -> "Limpieza automática (<100 MB libres): $filesStr eliminados"
            AppLanguage.FR -> "Nettoyage auto (<100 Mo libres) : $filesStr supprimés"
            AppLanguage.ID -> "Pembersihan otomatis (<100 MB kosong): $filesStr dihapus"
            AppLanguage.IT -> "Pulizia automatica (<100 MB liberi): $filesStr rimossi"
            AppLanguage.PL -> "Auto-czyszczenie (<100 MB wolnego): usunięto $filesStr"
            AppLanguage.PT -> "Limpeza automática (<100 MB livres): $filesStr removidos"
            AppLanguage.KO -> "자동 정리 (여유 공간 <100MB): $filesStr 삭제됨"
            AppLanguage.EN -> "Auto-cleanup (<100 MB free): removed $filesStr"
        }
    }

    fun lanFilesDeletedNote(deletedCount: Int): String {
        val filesStr = formatFiles(deletedCount)
        return when (language) {
            AppLanguage.RU -> "Удалено из кэша: $filesStr"
            AppLanguage.ZH_TW -> "已從快取刪除：$filesStr"
            AppLanguage.JA -> "キャッシュから削除: $filesStr"
            AppLanguage.DE -> "Aus Cache gelöscht: $filesStr"
            AppLanguage.ES -> "Eliminado de la caché: $filesStr"
            AppLanguage.FR -> "Supprimé du cache : $filesStr"
            AppLanguage.ID -> "Dihapus dari cache: $filesStr"
            AppLanguage.IT -> "Rimosso dalla cache: $filesStr"
            AppLanguage.PL -> "Usunięto z pamięci podręcznej: $filesStr"
            AppLanguage.PT -> "Removido do cache: $filesStr"
            AppLanguage.KO -> "캐시에서 삭제됨: $filesStr"
            AppLanguage.EN -> "Removed from cache: $filesStr"
        }
    }

    fun lanLocalNetworkSubtitle(ip: String, port: Int): String = when (language) {
        AppLanguage.RU -> "Локальная сеть Wi-Fi • $ip:$port"
        AppLanguage.ZH_TW -> "區域網路 Wi-Fi • $ip:$port"
        AppLanguage.JA -> "ローカル Wi-Fi • $ip:$port"
        AppLanguage.DE -> "Lokales WLAN • $ip:$port"
        AppLanguage.ES -> "Red local Wi-Fi • $ip:$port"
        AppLanguage.FR -> "Réseau local Wi-Fi • $ip:$port"
        AppLanguage.ID -> "Jaringan lokal Wi-Fi • $ip:$port"
        AppLanguage.IT -> "Rete locale Wi-Fi • $ip:$port"
        AppLanguage.PL -> "Sieć lokalna Wi-Fi • $ip:$port"
        AppLanguage.PT -> "Rede local Wi-Fi • $ip:$port"
        AppLanguage.KO -> "로컬 Wi-Fi 네트워크 • $ip:$port"
        AppLanguage.EN -> "Local Wi-Fi network • $ip:$port"
    }

    fun lanCacheStatusLine(usedMb: String, freeMb: String): String = when (language) {
        AppLanguage.RU -> "Кэш: $usedMb • Свободно: $freeMb"
        AppLanguage.ZH_TW -> "快取：$usedMb • 可用：$freeMb"
        AppLanguage.JA -> "キャッシュ: $usedMb • 空き: $freeMb"
        AppLanguage.DE -> "Cache: $usedMb • Frei: $freeMb"
        AppLanguage.ES -> "Caché: $usedMb • Libre: $freeMb"
        AppLanguage.FR -> "Cache : $usedMb • Libre : $freeMb"
        AppLanguage.ID -> "Cache: $usedMb • Kosong: $freeMb"
        AppLanguage.IT -> "Cache: $usedMb • Liberi: $freeMb"
        AppLanguage.PL -> "Pamięć: $usedMb • Wolne: $freeMb"
        AppLanguage.PT -> "Cache: $usedMb • Livre: $freeMb"
        AppLanguage.KO -> "캐시: $usedMb • 여유 공간: $freeMb"
        AppLanguage.EN -> "Cache: $usedMb • Free: $freeMb"
    }

    val lanAutoCleanupHint: String
        get() = when (language) {
            AppLanguage.RU -> "Автоочистка старых треков при свободном месте < 100 МБ"
            AppLanguage.ZH_TW -> "可用空間低於 100 MB 時自動清理舊曲目"
            AppLanguage.JA -> "空き容量が100 MB未満になると古い曲を自動削除します"
            AppLanguage.DE -> "Automatische Bereinigung alter Titel bei < 100 MB freiem Speicher"
            AppLanguage.ES -> "Limpieza automática de pistas antiguas si quedan < 100 MB libres"
            AppLanguage.FR -> "Nettoyage auto des anciens titres si < 100 Mo d'espace libre"
            AppLanguage.ID -> "Pembersihan otomatis lagu lama saat ruang kosong < 100 MB"
            AppLanguage.IT -> "Pulizia automatica dei brani meno recenti sotto i 100 MB liberi"
            AppLanguage.PL -> "Automatyczne usuwanie starszych utworów przy < 100 MB wolnego miejsca"
            AppLanguage.PT -> "Limpeza automática de faixas antigas quando houver < 100 MB livres"
            AppLanguage.KO -> "여유 공간이 100MB 미만일 때 오래된 곡 자동 정리"
            AppLanguage.EN -> "Automatically evicts oldest tracks when free space drops below 100 MB"
        }

    val lanCreateRoomTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Создать комнату в локальной сети"
            AppLanguage.ZH_TW -> "在區域網路建立房間"
            AppLanguage.JA -> "ローカルネットワークでルームを作成"
            AppLanguage.DE -> "Raum im lokalen Netzwerk erstellen"
            AppLanguage.ES -> "Crear sala en red local"
            AppLanguage.FR -> "Créer un salon sur le réseau local"
            AppLanguage.ID -> "Buat ruangan di jaringan lokal"
            AppLanguage.IT -> "Crea stanza sulla rete locale"
            AppLanguage.PL -> "Utwórz pokój w sieci lokalnej"
            AppLanguage.PT -> "Criar sala na rede local"
            AppLanguage.KO -> "로컬 네트워크에서 방 만들기"
            AppLanguage.EN -> "Create room on local network"
        }

    val lanCreateRoomSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Другие устройства в том же Wi-Fi смогут подключиться по 6-значному коду"
            AppLanguage.ZH_TW -> "同一 Wi-Fi 下的其他裝置可透過 6 位代碼連線"
            AppLanguage.JA -> "同じWi-Fi内の端末が6桁のコードで参加できます"
            AppLanguage.DE -> "Andere Geräte im selben WLAN können per 6-stelligem Code beitreten"
            AppLanguage.ES -> "Otros dispositivos en el mismo Wi-Fi podrán unirse con un código de 6 dígitos"
            AppLanguage.FR -> "Les appareils sur le même Wi-Fi pourront rejoindre via un code à 6 caractères"
            AppLanguage.ID -> "Perangkat lain di Wi-Fi yang sama dapat bergabung dengan kode 6 karakter"
            AppLanguage.IT -> "Gli altri dispositivi sullo stesso Wi-Fi potranno unirsi con un codice a 6 caratteri"
            AppLanguage.PL -> "Inne urządzenia w tym samym Wi-Fi dołączą za pomocą 6-znakowego kodu"
            AppLanguage.PT -> "Outros dispositivos no mesmo Wi-Fi podem entrar com um código de 6 caracteres"
            AppLanguage.KO -> "같은 Wi-Fi의 다른 기기가 6자리 코드로 참여할 수 있습니다"
            AppLanguage.EN -> "Other devices on the same Wi-Fi can join using a 6-character code"
        }

    val lanCreateRoomButton: String
        get() = when (language) {
            AppLanguage.RU -> "Создать комнату"
            AppLanguage.ZH_TW -> "建立房間"
            AppLanguage.JA -> "ルームを作成"
            AppLanguage.DE -> "Raum erstellen"
            AppLanguage.ES -> "Crear sala"
            AppLanguage.FR -> "Créer un salon"
            AppLanguage.ID -> "Buat Ruangan"
            AppLanguage.IT -> "Crea stanza"
            AppLanguage.PL -> "Utwórz pokój"
            AppLanguage.PT -> "Criar sala"
            AppLanguage.KO -> "방 만들기"
            AppLanguage.EN -> "Create Room"
        }

    val lanJoinByCodeTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Подключиться по коду комнаты"
            AppLanguage.ZH_TW -> "輸入房間代碼加入"
            AppLanguage.JA -> "ルームコードで参加"
            AppLanguage.DE -> "Per Raumcode beitreten"
            AppLanguage.ES -> "Unirse con código de sala"
            AppLanguage.FR -> "Rejoindre avec un code"
            AppLanguage.ID -> "Gabung dengan kode ruangan"
            AppLanguage.IT -> "Unisciti tramite codice stanza"
            AppLanguage.PL -> "Dołącz za pomocą kodu pokoju"
            AppLanguage.PT -> "Entrar com código da sala"
            AppLanguage.KO -> "방 코드로 참여"
            AppLanguage.EN -> "Join by room code"
        }

    val lanJoinCodePlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "Код (напр. 016442) или IP"
            AppLanguage.ZH_TW -> "代碼（如 016442）或 IP"
            AppLanguage.JA -> "コード（例: 016442）またはIP"
            AppLanguage.DE -> "Code (z. B. 016442) oder IP"
            AppLanguage.ES -> "Código (ej. 016442) o IP"
            AppLanguage.FR -> "Code (ex. 016442) ou IP"
            AppLanguage.ID -> "Kode (mis. 016442) atau IP"
            AppLanguage.IT -> "Codice (es. 016442) o IP"
            AppLanguage.PL -> "Kod (np. 016442) lub IP"
            AppLanguage.PT -> "Código (ex. 016442) ou IP"
            AppLanguage.KO -> "코드(예: 016442) 또는 IP"
            AppLanguage.EN -> "Code (e.g. 016442) or IP"
        }

    val lanJoinButton: String
        get() = when (language) {
            AppLanguage.RU -> "Войти"
            AppLanguage.ZH_TW -> "加入"
            AppLanguage.JA -> "参加"
            AppLanguage.DE -> "Beitreten"
            AppLanguage.ES -> "Unirse"
            AppLanguage.FR -> "Rejoindre"
            AppLanguage.ID -> "Gabung"
            AppLanguage.IT -> "Unisciti"
            AppLanguage.PL -> "Dołącz"
            AppLanguage.PT -> "Entrar"
            AppLanguage.KO -> "참여"
            AppLanguage.EN -> "Join"
        }

    val lanHostStatus: String
        get() = when (language) {
            AppLanguage.RU -> "Вы хост комнаты"
            AppLanguage.ZH_TW -> "您是房間主機"
            AppLanguage.JA -> "あなたがルームのホストです"
            AppLanguage.DE -> "Sie sind der Host"
            AppLanguage.ES -> "Eres el anfitrión de la sala"
            AppLanguage.FR -> "Vous êtes l'hôte du salon"
            AppLanguage.ID -> "Anda adalah host ruangan"
            AppLanguage.IT -> "Sei l'host della stanza"
            AppLanguage.PL -> "Jesteś hostem pokoju"
            AppLanguage.PT -> "Você é o host da sala"
            AppLanguage.KO -> "방 호스트입니다"
            AppLanguage.EN -> "You are hosting the room"
        }

    val lanJoinedStatus: String
        get() = when (language) {
            AppLanguage.RU -> "Подключено к комнате"
            AppLanguage.ZH_TW -> "已連線至房間"
            AppLanguage.JA -> "ルームに接続中"
            AppLanguage.DE -> "Mit Raum verbunden"
            AppLanguage.ES -> "Conectado a la sala"
            AppLanguage.FR -> "Connecté au salon"
            AppLanguage.ID -> "Terhubung ke ruangan"
            AppLanguage.IT -> "Connesso alla stanza"
            AppLanguage.PL -> "Połączono z pokojem"
            AppLanguage.PT -> "Conectado à sala"
            AppLanguage.KO -> "방에 연결됨"
            AppLanguage.EN -> "Connected to room"
        }

    val lanWaitingForPeersTrackLoad: String
        get() = when (language) {
            AppLanguage.RU -> "Загрузка трека у участников..."
            AppLanguage.ZH_TW -> "正在等待所有成員載入曲目..."
            AppLanguage.JA -> "参加者の曲の読み込みを待機中..."
            AppLanguage.DE -> "Titel wird bei allen Teilnehmern geladen..."
            AppLanguage.ES -> "Cargando pista en los participantes..."
            AppLanguage.FR -> "Chargement du titre chez les participants..."
            AppLanguage.ID -> "Memuat lagu di perangkat peserta..."
            AppLanguage.IT -> "Caricamento brano sui partecipanti..."
            AppLanguage.PL -> "Wczytywanie utworu u uczestników..."
            AppLanguage.PT -> "Carregando faixa nos participantes..."
            AppLanguage.KO -> "참가자들의 곡 로딩 대기 중..."
            AppLanguage.EN -> "Loading track on participants..."
        }

    fun lanRoomCodeLabel(code: String): String = when (language) {
        AppLanguage.RU -> "Код: $code"
        AppLanguage.ZH_TW -> "代碼：$code"
        AppLanguage.JA -> "コード: $code"
        AppLanguage.DE -> "Code: $code"
        AppLanguage.ES -> "Código: $code"
        AppLanguage.FR -> "Code : $code"
        AppLanguage.ID -> "Kode: $code"
        AppLanguage.IT -> "Codice: $code"
        AppLanguage.PL -> "Kod: $code"
        AppLanguage.PT -> "Código: $code"
        AppLanguage.KO -> "코드: $code"
        AppLanguage.EN -> "Code: $code"
    }

    val lanStopButton: String
        get() = when (language) {
            AppLanguage.RU -> "Завершить"
            AppLanguage.ZH_TW -> "結束"
            AppLanguage.JA -> "終了"
            AppLanguage.DE -> "Beenden"
            AppLanguage.ES -> "Salir"
            AppLanguage.FR -> "Quitter"
            AppLanguage.ID -> "Keluar"
            AppLanguage.IT -> "Termina"
            AppLanguage.PL -> "Zakończ"
            AppLanguage.PT -> "Encerrar"
            AppLanguage.KO -> "종료"
            AppLanguage.EN -> "Leave"
        }

    val lanAddTrackHint: String
        get() = when (language) {
            AppLanguage.RU -> "Добавить трек в общую очередь (кэшируется у всех участников)"
            AppLanguage.ZH_TW -> "將曲目加入共享佇列（所有成員皆會快取）"
            AppLanguage.JA -> "共有キューに曲を追加（全メンバーにキャッシュされます）"
            AppLanguage.DE -> "Titel zur gemeinsamen Warteschlange hinzufügen"
            AppLanguage.ES -> "Añadir pista a la cola compartida"
            AppLanguage.FR -> "Ajouter un titre à la file partagée"
            AppLanguage.ID -> "Tambahkan lagu ke antrean bersama"
            AppLanguage.IT -> "Aggiungi brano alla coda condivisa"
            AppLanguage.PL -> "Dodaj utwór do wspólnej kolejki"
            AppLanguage.PT -> "Adicionar faixa à fila compartilhada"
            AppLanguage.KO -> "공유 대기열에 곡 추가 (모든 참여자에게 캐시됨)"
            AppLanguage.EN -> "Add track to shared queue (cached across all peers)"
        }

    val lanInCacheBadge: String
        get() = when (language) {
            AppLanguage.RU -> "В кэше"
            AppLanguage.ZH_TW -> "已快取"
            AppLanguage.JA -> "キャッシュ済"
            AppLanguage.DE -> "Im Cache"
            AppLanguage.ES -> "En caché"
            AppLanguage.FR -> "En cache"
            AppLanguage.ID -> "Di cache"
            AppLanguage.IT -> "In cache"
            AppLanguage.PL -> "W pamięci"
            AppLanguage.PT -> "Em cache"
            AppLanguage.KO -> "캐시됨"
            AppLanguage.EN -> "Cached"
        }

    val lanShareBadge: String
        get() = when (language) {
            AppLanguage.RU -> "В очередь"
            AppLanguage.ZH_TW -> "分享"
            AppLanguage.JA -> "共有"
            AppLanguage.DE -> "Teilen"
            AppLanguage.ES -> "Compartir"
            AppLanguage.FR -> "Partager"
            AppLanguage.ID -> "Bagikan"
            AppLanguage.IT -> "Condividi"
            AppLanguage.PL -> "Udostępnij"
            AppLanguage.PT -> "Compartilhar"
            AppLanguage.KO -> "공유"
            AppLanguage.EN -> "Share"
        }

    val infoTitleLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Название"
            AppLanguage.ZH_TW -> "名稱"
            AppLanguage.JA -> "タイトル"
            AppLanguage.DE -> "Titel"
            AppLanguage.ES -> "Título"
            AppLanguage.FR -> "Titre"
            AppLanguage.ID -> "Judul"
            AppLanguage.IT -> "Titolo"
            AppLanguage.PL -> "Tytuł"
            AppLanguage.PT -> "Título"
            AppLanguage.KO -> "제목"
            AppLanguage.EN -> "Title"
        }

    val infoTypeLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Тип"
            AppLanguage.ZH_TW -> "類型"
            AppLanguage.JA -> "種類"
            AppLanguage.DE -> "Typ"
            AppLanguage.ES -> "Tipo"
            AppLanguage.FR -> "Type"
            AppLanguage.ID -> "Jenis"
            AppLanguage.IT -> "Tipo"
            AppLanguage.PL -> "Typ"
            AppLanguage.PT -> "Tipo"
            AppLanguage.KO -> "유형"
            AppLanguage.EN -> "Type"
        }

    val infoTrackCountLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Количество треков"
            AppLanguage.ZH_TW -> "曲目數量"
            AppLanguage.JA -> "トラック数"
            AppLanguage.DE -> "Titelanzahl"
            AppLanguage.ES -> "Cantidad de pistas"
            AppLanguage.FR -> "Nombre de titres"
            AppLanguage.ID -> "Jumlah lagu"
            AppLanguage.IT -> "Numero di brani"
            AppLanguage.PL -> "Liczba utworów"
            AppLanguage.PT -> "Quantidade de faixas"
            AppLanguage.KO -> "트랙 수"
            AppLanguage.EN -> "Track count"
        }

    val infoTotalDurationLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Общая длительность"
            AppLanguage.ZH_TW -> "總時長"
            AppLanguage.JA -> "合計再生時間"
            AppLanguage.DE -> "Gesamtdauer"
            AppLanguage.ES -> "Duración total"
            AppLanguage.FR -> "Durée totale"
            AppLanguage.ID -> "Total durasi"
            AppLanguage.IT -> "Durata totale"
            AppLanguage.PL -> "Całkowity czas"
            AppLanguage.PT -> "Duração total"
            AppLanguage.KO -> "총 재생 시간"
            AppLanguage.EN -> "Total duration"
        }

    val infoReleaseYearLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Год выпуска"
            AppLanguage.ZH_TW -> "發行年份"
            AppLanguage.JA -> "リリース年"
            AppLanguage.DE -> "Erscheinungsjahr"
            AppLanguage.ES -> "Año de lanzamiento"
            AppLanguage.FR -> "Année de sortie"
            AppLanguage.ID -> "Tahun rilis"
            AppLanguage.IT -> "Anno di uscita"
            AppLanguage.PL -> "Rok wydania"
            AppLanguage.PT -> "Ano de lançamento"
            AppLanguage.KO -> "발매 연도"
            AppLanguage.EN -> "Release year"
        }

    val infoFormatLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Формат аудио"
            AppLanguage.ZH_TW -> "音訊格式"
            AppLanguage.JA -> "オーディオ形式"
            AppLanguage.DE -> "Audioformat"
            AppLanguage.ES -> "Formato de audio"
            AppLanguage.FR -> "Format audio"
            AppLanguage.ID -> "Format audio"
            AppLanguage.IT -> "Formato audio"
            AppLanguage.PL -> "Format audio"
            AppLanguage.PT -> "Formato de áudio"
            AppLanguage.KO -> "오디오 포맷"
            AppLanguage.EN -> "Audio format"
        }

    val infoFolderLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Папка"
            AppLanguage.ZH_TW -> "資料夾"
            AppLanguage.JA -> "フォルダ"
            AppLanguage.DE -> "Ordner"
            AppLanguage.ES -> "Carpeta"
            AppLanguage.FR -> "Dossier"
            AppLanguage.ID -> "Folder"
            AppLanguage.IT -> "Cartella"
            AppLanguage.PL -> "Folder"
            AppLanguage.PT -> "Pasta"
            AppLanguage.KO -> "폴더"
            AppLanguage.EN -> "Folder"
        }

    fun infoArtistsHeader(count: Int): String = "${artistsTab} (${formatArtists(count)})"

    val deselectAllAction: String
        get() = when (language) {
            AppLanguage.RU -> "Снять выделение"
            AppLanguage.ZH_TW -> "取消全選"
            AppLanguage.JA -> "選択を解除"
            AppLanguage.DE -> "Auswahl aufheben"
            AppLanguage.ES -> "Deseleccionar todo"
            AppLanguage.FR -> "Tout désélectionner"
            AppLanguage.ID -> "Batalkan pilihan"
            AppLanguage.IT -> "Deseleziona tutto"
            AppLanguage.PL -> "Odznacz wszystko"
            AppLanguage.PT -> "Desmarcar tudo"
            AppLanguage.KO -> "선택 해제"
            AppLanguage.EN -> "Deselect all"
        }

    val searchTracksPlaceholder: String
        get() = searchPlaceholder

    val statsListenTimeLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Время прослушивания"
            AppLanguage.ZH_TW -> "聆聽時間"
            AppLanguage.JA -> "再生時間"
            AppLanguage.DE -> "Hörzeit"
            AppLanguage.ES -> "Tiempo de escucha"
            AppLanguage.FR -> "Temps d'écoute"
            AppLanguage.ID -> "Waktu dengar"
            AppLanguage.IT -> "Tempo di ascolto"
            AppLanguage.PL -> "Czas słuchania"
            AppLanguage.PT -> "Tempo de reprodução"
            AppLanguage.KO -> "감상 시간"
            AppLanguage.EN -> "Listening time"
        }

    val statsPlaysLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Прослушиваний"
            AppLanguage.ZH_TW -> "播放次數"
            AppLanguage.JA -> "再生回数"
            AppLanguage.DE -> "Wiedergaben"
            AppLanguage.ES -> "Reproducciones"
            AppLanguage.FR -> "Lectures"
            AppLanguage.ID -> "Pemutaran"
            AppLanguage.IT -> "Riproduzioni"
            AppLanguage.PL -> "Odtworzenia"
            AppLanguage.PT -> "Reproduções"
            AppLanguage.KO -> "재생 횟수"
            AppLanguage.EN -> "Total plays"
        }

    val statsUniqueTracksLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Уникальных треков"
            AppLanguage.ZH_TW -> "不重複曲目"
            AppLanguage.JA -> "ユニーク曲数"
            AppLanguage.DE -> "Einzigartige Titel"
            AppLanguage.ES -> "Pistas únicas"
            AppLanguage.FR -> "Titres uniques"
            AppLanguage.ID -> "Lagu unik"
            AppLanguage.IT -> "Brani unici"
            AppLanguage.PL -> "Unikalne utwory"
            AppLanguage.PT -> "Faixas únicas"
            AppLanguage.KO -> "고유 트랙"
            AppLanguage.EN -> "Unique tracks"
        }

    val statsArtistsLabel: String
        get() = artistsTab

    val statsEmptyTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Пока нет данных о прослушиваниях"
            AppLanguage.ZH_TW -> "尚無聆聽紀錄"
            AppLanguage.JA -> "再生データがまだありません"
            AppLanguage.DE -> "Noch keine Hördaten vorhanden"
            AppLanguage.ES -> "Aún no hay datos de escucha"
            AppLanguage.FR -> "Aucune donnée d'écoute pour le moment"
            AppLanguage.ID -> "Belum ada data mendengarkan"
            AppLanguage.IT -> "Nessun dato di ascolto disponibile"
            AppLanguage.PL -> "Brak danych o słuchaniu"
            AppLanguage.PT -> "Ainda não há dados de reprodução"
            AppLanguage.KO -> "아직 감상 데이터가 없습니다"
            AppLanguage.EN -> "No listening data yet"
        }

    val statsEmptySubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Слушайте музыку, чтобы увидеть статистику по трекам, исполнителям и альбомам"
            AppLanguage.ZH_TW -> "播放音樂即可查看曲目、演出者與專輯的統計資料"
            AppLanguage.JA -> "音楽を再生すると、曲・アーティスト・アルバムの統計が表示されます"
            AppLanguage.DE -> "Spielen Sie Musik ab, um Statistiken zu Titeln, Künstlern und Alben zu sehen"
            AppLanguage.ES -> "Reproduce música para ver estadísticas de pistas, artistas y álbumes"
            AppLanguage.FR -> "Écoutez de la musique pour voir vos statistiques par titre, artiste et album"
            AppLanguage.ID -> "Putar musik untuk melihat statistik lagu, artis, dan album"
            AppLanguage.IT -> "Ascolta musica per visualizzare le statistiche di brani, artisti e album"
            AppLanguage.PL -> "Odtwarzaj muzykę, aby zobaczyć statystyki utworów, wykonawców i albumów"
            AppLanguage.PT -> "Ouça música para ver estatísticas de faixas, artistas e álbuns"
            AppLanguage.KO -> "음악을 감상하면 트랙, 아티스트, 앨범별 통계가 여기에 표시됩니다"
            AppLanguage.EN -> "Play music to see statistics for your tracks, artists, and albums"
        }

    val statsCountThresholdHint: String
        get() = when (language) {
            AppLanguage.RU -> "Прослушивание засчитывается после 80% трека"
            AppLanguage.ZH_TW -> "播放達曲目長度的 80% 後計為一次播放"
            AppLanguage.JA -> "曲の80%以上を再生すると1回としてカウントされます"
            AppLanguage.DE -> "Eine Wiedergabe zählt ab 80 % der Titeldauer"
            AppLanguage.ES -> "La reproducción se cuenta tras escuchar el 80 % de la pista"
            AppLanguage.FR -> "Une écoute est comptabilisée après 80 % du titre"
            AppLanguage.ID -> "Pemutaran dihitung setelah mendengarkan 80% lagu"
            AppLanguage.IT -> "L'ascolto viene conteggiato dopo l'80% del brano"
            AppLanguage.PL -> "Odtworzenie jest zaliczane po przesłuchaniu 80% utworu"
            AppLanguage.PT -> "A reprodução é contabilizada após ouvir 80% da faixa"
            AppLanguage.KO -> "곡의 80% 이상을 재생하면 감상 횟수로 집계됩니다"
            AppLanguage.EN -> "A play is counted after listening to 80% of a track"
        }

    val statsTopTracksTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Топ треков"
            AppLanguage.ZH_TW -> "熱門曲目"
            AppLanguage.JA -> "トップトラック"
            AppLanguage.DE -> "Top-Titel"
            AppLanguage.ES -> "Pistas principales"
            AppLanguage.FR -> "Meilleurs titres"
            AppLanguage.ID -> "Lagu Teratas"
            AppLanguage.IT -> "Brani più ascoltati"
            AppLanguage.PL -> "Najpopularniejsze utwory"
            AppLanguage.PT -> "Faixas mais ouvidas"
            AppLanguage.KO -> "인기 트랙"
            AppLanguage.EN -> "Top Tracks"
        }

    val statsTopTracksSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Самые прослушиваемые композиции за выбранный период"
            AppLanguage.ZH_TW -> "所選期間內最常播放的曲目"
            AppLanguage.JA -> "選択した期間で最も再生された曲"
            AppLanguage.DE -> "Meistgehörte Titel im ausgewählten Zeitraum"
            AppLanguage.ES -> "Canciones más escuchadas en el período seleccionado"
            AppLanguage.FR -> "Titres les plus écoutés sur la période choisie"
            AppLanguage.ID -> "Lagu yang paling sering diputar pada periode ini"
            AppLanguage.IT -> "Brani più riprodotti nel periodo selezionato"
            AppLanguage.PL -> "Najczęściej słuchane utwory w wybranym okresie"
            AppLanguage.PT -> "Músicas mais tocadas no período selecionado"
            AppLanguage.KO -> "선택한 기간 동안 가장 많이 재생한 곡"
            AppLanguage.EN -> "Most played tracks in the selected period"
        }

    val statsTopArtistsTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Топ исполнителей"
            AppLanguage.ZH_TW -> "熱門演出者"
            AppLanguage.JA -> "トップアーティスト"
            AppLanguage.DE -> "Top-Künstler"
            AppLanguage.ES -> "Artistas principales"
            AppLanguage.FR -> "Meilleurs artistes"
            AppLanguage.ID -> "Artis Teratas"
            AppLanguage.IT -> "Artisti più ascoltati"
            AppLanguage.PL -> "Najpopularniejsi wykonawcy"
            AppLanguage.PT -> "Artistas mais ouvidos"
            AppLanguage.KO -> "인기 아티스트"
            AppLanguage.EN -> "Top Artists"
        }

    val statsTopArtistsSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Исполнители по общему времени прослушивания"
            AppLanguage.ZH_TW -> "依總聆聽時間排序的演出者"
            AppLanguage.JA -> "総再生時間順のアーティスト"
            AppLanguage.DE -> "Künstler nach gesamter Hörzeit"
            AppLanguage.ES -> "Artistas por tiempo total de escucha"
            AppLanguage.FR -> "Artistes classés par temps d'écoute total"
            AppLanguage.ID -> "Artis berdasarkan total waktu dengar"
            AppLanguage.IT -> "Artisti per tempo totale di ascolto"
            AppLanguage.PL -> "Wykonawcy według łącznego czasu słuchania"
            AppLanguage.PT -> "Artistas por tempo total de reprodução"
            AppLanguage.KO -> "총 감상 시간 기준 아티스트"
            AppLanguage.EN -> "Artists ranked by total listening time"
        }

    val statsTopAlbumsTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Топ альбомов"
            AppLanguage.ZH_TW -> "熱門專輯"
            AppLanguage.JA -> "トップアルバム"
            AppLanguage.DE -> "Top-Alben"
            AppLanguage.ES -> "Álbumes principales"
            AppLanguage.FR -> "Meilleurs albums"
            AppLanguage.ID -> "Album Teratas"
            AppLanguage.IT -> "Album più ascoltati"
            AppLanguage.PL -> "Najpopularniejsze albumy"
            AppLanguage.PT -> "Álbuns mais ouvidos"
            AppLanguage.KO -> "인기 앨범"
            AppLanguage.EN -> "Top Albums"
        }

    val statsTopAlbumsSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Альбомы и релизы, которые вы слушали чаще всего"
            AppLanguage.ZH_TW -> "您最常聆聽的專輯與發行作品"
            AppLanguage.JA -> "最もよく聴いたアルバムとリリース"
            AppLanguage.DE -> "Alben und Releases, die Sie am häufigsten gehört haben"
            AppLanguage.ES -> "Álbumes y lanzamientos que más has escuchado"
            AppLanguage.FR -> "Albums et sorties que vous avez le plus écoutés"
            AppLanguage.ID -> "Album dan rilisan yang paling sering Anda dengarkan"
            AppLanguage.IT -> "Album e uscite che hai ascoltato più spesso"
            AppLanguage.PL -> "Albumy i wydania, których słuchasz najczęściej"
            AppLanguage.PT -> "Álbuns e lançamentos que você mais ouviu"
            AppLanguage.KO -> "가장 자주 들은 앨범 및 릴리스"
            AppLanguage.EN -> "Albums and releases you listened to most"
        }

    fun queueNextAndHistorySubtitle(nextCount: Int, historyCount: Int): String = when (language) {
        AppLanguage.RU -> "Далее: ${formatTracksCount(nextCount)} • История: ${formatTracksCount(historyCount)}"
        AppLanguage.ZH_TW -> "接下來：${formatTracksCount(nextCount)} • 歷史紀錄：${formatTracksCount(historyCount)}"
        AppLanguage.JA -> "次へ: ${formatTracksCount(nextCount)} • 履歴: ${formatTracksCount(historyCount)}"
        AppLanguage.DE -> "Als Nächstes: ${formatTracksCount(nextCount)} • Verlauf: ${formatTracksCount(historyCount)}"
        AppLanguage.ES -> "Siguiente: ${formatTracksCount(nextCount)} • Historial: ${formatTracksCount(historyCount)}"
        AppLanguage.FR -> "À suivre : ${formatTracksCount(nextCount)} • Historique : ${formatTracksCount(historyCount)}"
        AppLanguage.ID -> "Berikutnya: ${formatTracksCount(nextCount)} • Riwayat: ${formatTracksCount(historyCount)}"
        AppLanguage.IT -> "In coda: ${formatTracksCount(nextCount)} • Cronologia: ${formatTracksCount(historyCount)}"
        AppLanguage.PL -> "Następne: ${formatTracksCount(nextCount)} • Historia: ${formatTracksCount(historyCount)}"
        AppLanguage.PT -> "A seguir: ${formatTracksCount(nextCount)} • Histórico: ${formatTracksCount(historyCount)}"
        AppLanguage.KO -> "다음 재생: ${formatTracksCount(nextCount)} • 기록: ${formatTracksCount(historyCount)}"
        AppLanguage.EN -> "Up next: ${formatTracksCount(nextCount)} • History: ${formatTracksCount(historyCount)}"
    }

    val queueEmptyText: String
        get() = when (language) {
            AppLanguage.RU -> "Очередь воспроизведения пуста"
            AppLanguage.ZH_TW -> "播放佇列為空"
            AppLanguage.JA -> "再生キューは空です"
            AppLanguage.DE -> "Wiedergabewarteschlange ist leer"
            AppLanguage.ES -> "La cola de reproducción está vacía"
            AppLanguage.FR -> "La file d'attente est vide"
            AppLanguage.ID -> "Antrean pemutaran kosong"
            AppLanguage.IT -> "La coda di riproduzione è vuota"
            AppLanguage.PL -> "Kolejka odtwarzania jest pusta"
            AppLanguage.PT -> "A fila de reprodução está vazia"
            AppLanguage.KO -> "재생 대기열이 비어 있습니다"
            AppLanguage.EN -> "Playback queue is empty"
        }

    fun queueHistoryHeader(count: Int): String = when (language) {
        AppLanguage.RU -> "История прослушивания (${formatTracksCount(count)})"
        AppLanguage.ZH_TW -> "播放紀錄 (${formatTracksCount(count)})"
        AppLanguage.JA -> "再生履歴 (${formatTracksCount(count)})"
        AppLanguage.DE -> "Hörverlauf (${formatTracksCount(count)})"
        AppLanguage.ES -> "Historial de reproducción (${formatTracksCount(count)})"
        AppLanguage.FR -> "Historique d'écoute (${formatTracksCount(count)})"
        AppLanguage.ID -> "Riwayat pemutaran (${formatTracksCount(count)})"
        AppLanguage.IT -> "Cronologia di ascolto (${formatTracksCount(count)})"
        AppLanguage.PL -> "Historia odtwarzania (${formatTracksCount(count)})"
        AppLanguage.PT -> "Histórico de reprodução (${formatTracksCount(count)})"
        AppLanguage.KO -> "재생 기록 (${formatTracksCount(count)})"
        AppLanguage.EN -> "Listening history (${formatTracksCount(count)})"
    }

    val queueHideHistory: String
        get() = when (language) {
            AppLanguage.RU -> "Скрыть историю"
            AppLanguage.ZH_TW -> "隱藏紀錄"
            AppLanguage.JA -> "履歴を隠す"
            AppLanguage.DE -> "Verlauf ausblenden"
            AppLanguage.ES -> "Ocultar historial"
            AppLanguage.FR -> "Masquer l'historique"
            AppLanguage.ID -> "Sembunyikan riwayat"
            AppLanguage.IT -> "Nascondi cronologia"
            AppLanguage.PL -> "Ukryj historię"
            AppLanguage.PT -> "Ocultar histórico"
            AppLanguage.KO -> "기록 숨기기"
            AppLanguage.EN -> "Hide history"
        }

    val queueShowHistory: String
        get() = when (language) {
            AppLanguage.RU -> "Показать историю"
            AppLanguage.ZH_TW -> "顯示紀錄"
            AppLanguage.JA -> "履歴を表示"
            AppLanguage.DE -> "Verlauf anzeigen"
            AppLanguage.ES -> "Mostrar historial"
            AppLanguage.FR -> "Afficher l'historique"
            AppLanguage.ID -> "Tampilkan riwayat"
            AppLanguage.IT -> "Mostra cronologia"
            AppLanguage.PL -> "Pokaż historię"
            AppLanguage.PT -> "Mostrar histórico"
            AppLanguage.KO -> "기록 표시"
            AppLanguage.EN -> "Show history"
        }

    val queuePlayedBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Прослушано"
            AppLanguage.ZH_TW -> "已播放"
            AppLanguage.JA -> "再生済み"
            AppLanguage.DE -> "Gespielt"
            AppLanguage.ES -> "Reproducido"
            AppLanguage.FR -> "Écouté"
            AppLanguage.ID -> "Diputar"
            AppLanguage.IT -> "Riprodotto"
            AppLanguage.PL -> "Odtworzono"
            AppLanguage.PT -> "Reproduzido"
            AppLanguage.KO -> "재생됨"
            AppLanguage.EN -> "Played"
        }

    val queueNowPlayingHeader: String
        get() = when (language) {
            AppLanguage.RU -> "Сейчас играет"
            AppLanguage.ZH_TW -> "正在播放"
            AppLanguage.JA -> "再生中"
            AppLanguage.DE -> "Aktuelle Wiedergabe"
            AppLanguage.ES -> "Reproduciendo ahora"
            AppLanguage.FR -> "En cours de lecture"
            AppLanguage.ID -> "Sedang diputar"
            AppLanguage.IT -> "In riproduzione"
            AppLanguage.PL -> "Teraz odtwarzane"
            AppLanguage.PT -> "Tocando agora"
            AppLanguage.KO -> "지금 재생 중"
            AppLanguage.EN -> "Now playing"
        }

    fun queueUpNextHeader(count: Int): String = when (language) {
        AppLanguage.RU -> "Далее в очереди (${formatTracksCount(count)})"
        AppLanguage.ZH_TW -> "接下來播放 (${formatTracksCount(count)})"
        AppLanguage.JA -> "次に再生 (${formatTracksCount(count)})"
        AppLanguage.DE -> "Als Nächstes (${formatTracksCount(count)})"
        AppLanguage.ES -> "A continuación (${formatTracksCount(count)})"
        AppLanguage.FR -> "À suivre (${formatTracksCount(count)})"
        AppLanguage.ID -> "Berikutnya dalam antrean (${formatTracksCount(count)})"
        AppLanguage.IT -> "Prossimi in coda (${formatTracksCount(count)})"
        AppLanguage.PL -> "Następne w kolejce (${formatTracksCount(count)})"
        AppLanguage.PT -> "A seguir na fila (${formatTracksCount(count)})"
        AppLanguage.KO -> "다음 재생 대기열 (${formatTracksCount(count)})"
        AppLanguage.EN -> "Up next in queue (${formatTracksCount(count)})"
    }

    val queueNoMoreTracks: String
        get() = when (language) {
            AppLanguage.RU -> "Больше нет треков в очереди"
            AppLanguage.ZH_TW -> "佇列中沒有更多曲目"
            AppLanguage.JA -> "キューにこれ以上曲はありません"
            AppLanguage.DE -> "Keine weiteren Titel in der Warteschlange"
            AppLanguage.ES -> "No hay más pistas en la cola"
            AppLanguage.FR -> "Plus aucun titre dans la file d'attente"
            AppLanguage.ID -> "Tidak ada lagu lagi dalam antrean"
            AppLanguage.IT -> "Nessun altro brano in coda"
            AppLanguage.PL -> "Brak kolejnych utworów w kolejce"
            AppLanguage.PT -> "Não há mais faixas na fila"
            AppLanguage.KO -> "대기열에 더 이상 트랙이 없습니다"
            AppLanguage.EN -> "No more tracks in queue"
        }

    val sleepTimerLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Таймер сна"
            AppLanguage.ZH_TW -> "睡眠定時器"
            AppLanguage.JA -> "スリープタイマー"
            AppLanguage.DE -> "Schlaftimer"
            AppLanguage.ES -> "Temporizador de apagado"
            AppLanguage.FR -> "Minuteur de veille"
            AppLanguage.ID -> "Timer Tidur"
            AppLanguage.IT -> "Timer di spegnimento"
            AppLanguage.PL -> "Wyłącznik czasowy"
            AppLanguage.PT -> "Timer de suspensão"
            AppLanguage.KO -> "취침 타이머"
            AppLanguage.EN -> "Sleep Timer"
        }

    fun sleepTimerRemaining(timeFormatted: String): String = when (language) {
        AppLanguage.RU -> "Осталось до паузы: $timeFormatted"
        AppLanguage.ZH_TW -> "距離暫停剩餘：$timeFormatted"
        AppLanguage.JA -> "一時停止まで残り: $timeFormatted"
        AppLanguage.DE -> "Verbleibend bis Pause: $timeFormatted"
        AppLanguage.ES -> "Tiempo restante: $timeFormatted"
        AppLanguage.FR -> "Temps restant avant pause : $timeFormatted"
        AppLanguage.ID -> "Tersisa hingga jeda: $timeFormatted"
        AppLanguage.IT -> "Tempo rimanente: $timeFormatted"
        AppLanguage.PL -> "Pozostało do pauzy: $timeFormatted"
        AppLanguage.PT -> "Tempo restante: $timeFormatted"
        AppLanguage.KO -> "일시정지까지 남은 시간: $timeFormatted"
        AppLanguage.EN -> "Remaining until pause: $timeFormatted"
    }

    val sleepTimerSubtitle: String
        get() = notifSleepTimerSetSubtitle(30)

    val sleepTimerTurnOff: String
        get() = when (language) {
            AppLanguage.RU -> "Отключить таймер"
            AppLanguage.ZH_TW -> "關閉定時器"
            AppLanguage.JA -> "タイマーをオフにする"
            AppLanguage.DE -> "Timer ausschalten"
            AppLanguage.ES -> "Desactivar temporizador"
            AppLanguage.FR -> "Désactiver le minuteur"
            AppLanguage.ID -> "Matikan timer"
            AppLanguage.IT -> "Disattiva timer"
            AppLanguage.PL -> "Wyłącz timer"
            AppLanguage.PT -> "Desativar timer"
            AppLanguage.KO -> "타이머 끄기"
            AppLanguage.EN -> "Turn off timer"
        }

    fun artistTracksAndReleasesSubtitle(trackCount: Int, albumCount: Int): String =
        "${formatTracks(trackCount)} • ${formatAlbums(albumCount)}"

    val singleInfoHeaderTitle: String
        get() = "${singleTypeLabel} • ${infoShortLabel}"

    val albumInfoHeaderTitle: String
        get() = "${albumTypeLabel} • ${infoShortLabel}"

    val playlistInfoHeaderTitle: String
        get() = "${playlistsTab} • ${infoShortLabel}"

    fun formatSinglesCount(count: Int): String = when (language) {
        AppLanguage.RU -> PluralForms(one = "%1\$d сингл", few = "%1\$d сингла", many = "%1\$d синглов", other = "%1\$d синглов").format(language, count)
        AppLanguage.EN -> PluralForms(one = "%1\$d single", other = "%1\$d singles").format(language, count)
        AppLanguage.ZH_TW -> "$count 首單曲"
        AppLanguage.JA -> "$count シングル"
        AppLanguage.DE -> PluralForms(one = "%1\$d Single", other = "%1\$d Singles").format(language, count)
        AppLanguage.ES -> PluralForms(one = "%1\$d sencillo", other = "%1\$d sencillos").format(language, count)
        AppLanguage.FR -> PluralForms(one = "%1\$d single", other = "%1\$d singles").format(language, count)
        AppLanguage.ID -> "$count single"
        AppLanguage.IT -> PluralForms(one = "%1\$d singolo", other = "%1\$d singoli").format(language, count)
        AppLanguage.PL -> PluralForms(one = "%1\$d singiel", few = "%1\$d single", many = "%1\$d singli", other = "%1\$d singla").format(language, count)
        AppLanguage.PT -> PluralForms(one = "%1\$d single", other = "%1\$d singles").format(language, count)
        AppLanguage.KO -> "싱글 ${count}개"
    }

    fun albumsAndSinglesHeaderSubtitle(albumsCount: Int, singlesCount: Int): String =
        "${formatAlbums(albumsCount)}, ${formatSinglesCount(singlesCount)}"

    fun selectedCountTitle(count: Int): String = when (language) {
        AppLanguage.RU -> "Выбрано: $count"
        AppLanguage.ZH_TW -> "已選取：$count"
        AppLanguage.JA -> "選択中: $count"
        AppLanguage.DE -> "Ausgewählt: $count"
        AppLanguage.ES -> "Seleccionado: $count"
        AppLanguage.FR -> "Sélectionné : $count"
        AppLanguage.ID -> "Dipilih: $count"
        AppLanguage.IT -> "Selezionati: $count"
        AppLanguage.PL -> "Wybrano: $count"
        AppLanguage.PT -> "Selecionado: $count"
        AppLanguage.KO -> "선택됨: $count"
        AppLanguage.EN -> "Selected: $count"
    }

    val playNextAction: String
        get() = when (language) {
            AppLanguage.RU -> "Включить следующим"
            AppLanguage.ZH_TW -> "下一首播放"
            AppLanguage.JA -> "次に再生"
            AppLanguage.DE -> "Als Nächstes abspielen"
            AppLanguage.ES -> "Reproducir siguiente"
            AppLanguage.FR -> "Lire ensuite"
            AppLanguage.ID -> "Putar berikutnya"
            AppLanguage.IT -> "Riproduci successivo"
            AppLanguage.PL -> "Odtwórz jako następny"
            AppLanguage.PT -> "Tocar a seguir"
            AppLanguage.KO -> "다음에 재생"
            AppLanguage.EN -> "Play next"
        }

    val addToQueueAction: String
        get() = when (language) {
            AppLanguage.RU -> "Добавить в очередь"
            AppLanguage.ZH_TW -> "加入佇列"
            AppLanguage.JA -> "キューに追加"
            AppLanguage.DE -> "Zur Warteschlange hinzufügen"
            AppLanguage.ES -> "Añadir a la cola"
            AppLanguage.FR -> "Ajouter à la file d'attente"
            AppLanguage.ID -> "Tambahkan ke antrean"
            AppLanguage.IT -> "Aggiungi alla coda"
            AppLanguage.PL -> "Dodaj do kolejki"
            AppLanguage.PT -> "Adicionar à fila"
            AppLanguage.KO -> "대기열에 추가"
            AppLanguage.EN -> "Add to queue"
        }

    val singlesPluralTabLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Синглы"
            AppLanguage.EN -> "Singles"
            AppLanguage.DE -> "Singles"
            AppLanguage.ES -> "Sencillos"
            AppLanguage.FR -> "Singles"
            AppLanguage.IT -> "Singoli"
            AppLanguage.PL -> "Single"
            AppLanguage.PT -> "Singles"
            AppLanguage.ID -> "Singel"
            AppLanguage.JA -> "シングル"
            AppLanguage.KO -> "싱글"
            AppLanguage.ZH_TW -> "單曲"
        }

    fun allFilterChip(count: Int): String = "$allFilterLabel ($count)"
    fun albumsFilterChip(count: Int): String = "$albumsTab ($count)"
    fun singlesFilterChip(count: Int): String = "$singlesPluralTabLabel ($count)"

    val grantPermissionButton: String
        get() = when (language) {
            AppLanguage.RU -> "Предоставить разрешение"
            AppLanguage.ZH_TW -> "授予權限"
            AppLanguage.JA -> "権限を許可する"
            AppLanguage.DE -> "Berechtigung erteilen"
            AppLanguage.ES -> "Conceder permiso"
            AppLanguage.FR -> "Accorder l'autorisation"
            AppLanguage.ID -> "Berikan izin"
            AppLanguage.IT -> "Concedi autorizzazione"
            AppLanguage.PL -> "Przyznaj uprawnienie"
            AppLanguage.PT -> "Conceder permissão"
            AppLanguage.KO -> "권한 허용"
            AppLanguage.EN -> "Grant permission"
        }

    val tabOrderTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Порядок разделов"
            AppLanguage.EN -> "Section Order"
            AppLanguage.ZH_TW -> "分頁順序"
            AppLanguage.JA -> "タブの並び順"
            AppLanguage.DE -> "Reihenfolge der Bereiche"
            AppLanguage.ES -> "Orden de secciones"
            AppLanguage.FR -> "Ordre des sections"
            AppLanguage.ID -> "Urutan Bagian"
            AppLanguage.IT -> "Ordine delle sezioni"
            AppLanguage.PL -> "Kolejność sekcji"
            AppLanguage.PT -> "Ordem das seções"
            AppLanguage.KO -> "탭 순서"
        }

    val tabOrderSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Перетащите за значок или используйте стрелки. Первый раздел открывается при запуске."
            AppLanguage.EN -> "Drag by handle or use arrows. The first section opens on launch."
            AppLanguage.ZH_TW -> "拖曳圖示或使用箭頭調整順序。啟動時預設開啟第一個分頁。"
            AppLanguage.JA -> "ハンドルをドラッグするか矢印で並べ替えます。最初のタブが起動時に開きます。"
            AppLanguage.DE -> "Ziehen oder Pfeile nutzen. Der erste Bereich wird beim Start geöffnet."
            AppLanguage.ES -> "Arrastra o usa las flechas. La primera sección se abre al iniciar."
            AppLanguage.FR -> "Glissez ou utilisez les flèches. La première section s'ouvre au démarrage."
            AppLanguage.ID -> "Seret ikon atau gunakan panah. Bagian pertama dibuka saat aplikasi dimulai."
            AppLanguage.IT -> "Trascina o usa le frecce. La prima sezione si apre all'avvio."
            AppLanguage.PL -> "Przeciągnij lub użyj strzałek. Pierwsza sekcja otwiera się po uruchomieniu."
            AppLanguage.PT -> "Arraste ou use as setas. A primeira seção abre ao iniciar."
            AppLanguage.KO -> "핸들을 드래그하거나 화살표를 사용하세요. 첫 번째 탭이 시작 시 열립니다."
        }

    val moveUpAction: String
        get() = when (language) {
            AppLanguage.RU -> "Переместить выше"
            AppLanguage.EN -> "Move up"
            AppLanguage.ZH_TW -> "上移"
            AppLanguage.JA -> "上へ移動"
            AppLanguage.DE -> "Nach oben"
            AppLanguage.ES -> "Mover arriba"
            AppLanguage.FR -> "Monter"
            AppLanguage.ID -> "Pindah ke atas"
            AppLanguage.IT -> "Sposta su"
            AppLanguage.PL -> "Przesuń w górę"
            AppLanguage.PT -> "Mover para cima"
            AppLanguage.KO -> "위로 이동"
        }

    val moveDownAction: String
        get() = when (language) {
            AppLanguage.RU -> "Переместить ниже"
            AppLanguage.EN -> "Move down"
            AppLanguage.ZH_TW -> "下移"
            AppLanguage.JA -> "下へ移動"
            AppLanguage.DE -> "Nach unten"
            AppLanguage.ES -> "Mover abajo"
            AppLanguage.FR -> "Descendre"
            AppLanguage.ID -> "Pindah ke bawah"
            AppLanguage.IT -> "Sposta giù"
            AppLanguage.PL -> "Przesuń w dół"
            AppLanguage.PT -> "Mover para baixo"
            AppLanguage.KO -> "아래로 이동"
        }

    val themeSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Тема"
            AppLanguage.EN -> "Theme"
            AppLanguage.ZH_TW -> "主題"
            AppLanguage.JA -> "テーマ"
            AppLanguage.DE -> "Design"
            AppLanguage.ES -> "Tema"
            AppLanguage.FR -> "Thème"
            AppLanguage.ID -> "Tema"
            AppLanguage.IT -> "Tema"
            AppLanguage.PL -> "Motyw"
            AppLanguage.PT -> "Tema"
            AppLanguage.KO -> "테마"
        }

    val themeSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Цветовая палитра по обложке трека или собственный акцентный цвет"
            AppLanguage.EN -> "Dynamic cover art palette or custom accent color"
            AppLanguage.ZH_TW -> "依封面動態取色或自訂強調色"
            AppLanguage.JA -> "カバー連動カラーまたはカスタムアクセントカラー"
            AppLanguage.DE -> "Farbpalette nach Albumcover oder eigene Akzentfarbe"
            AppLanguage.ES -> "Paleta según portada o color de acento personalizado"
            AppLanguage.FR -> "Palette selon la pochette ou couleur d'accent personnalisée"
            AppLanguage.ID -> "Palet warna sampul atau warna aksen kustom"
            AppLanguage.IT -> "Palette dalla copertina o colore di accento personalizzato"
            AppLanguage.PL -> "Paleta z okładki lub własny kolor akcentu"
            AppLanguage.PT -> "Paleta da capa ou cor de destaque personalizada"
            AppLanguage.KO -> "커버 기반 색상 또는 사용자 지정 강조 색상"
        }

    val playbackSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Воспроизведение"
            AppLanguage.EN -> "Playback"
            AppLanguage.ZH_TW -> "播放"
            AppLanguage.JA -> "再生"
            AppLanguage.DE -> "Wiedergabe"
            AppLanguage.ES -> "Reproducción"
            AppLanguage.FR -> "Lecture"
            AppLanguage.ID -> "Pemutaran"
            AppLanguage.IT -> "Riproduzione"
            AppLanguage.PL -> "Odtwarzanie"
            AppLanguage.PT -> "Reprodução"
            AppLanguage.KO -> "재생"
        }

    val playbackSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Плавный переход между треками"
            AppLanguage.EN -> "Smooth crossfade transition between tracks"
            AppLanguage.ZH_TW -> "曲目間平滑淡入淡出轉換"
            AppLanguage.JA -> "曲間のスムーズなクロスフェード切り替え"
            AppLanguage.DE -> "Sanfter Übergang zwischen Titeln"
            AppLanguage.ES -> "Transición suave entre pistas"
            AppLanguage.FR -> "Transition fluide entre les titres"
            AppLanguage.ID -> "Transisi mulus antar lagu"
            AppLanguage.IT -> "Transizione fluida tra i brani"
            AppLanguage.PL -> "Płynne przejście między utworami"
            AppLanguage.PT -> "Transição suave entre faixas"
            AppLanguage.KO -> "곡 간 부드러운 크로스페이드 전환"
        }

    val customColorHueLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Оттенок"
            AppLanguage.EN -> "Hue"
            AppLanguage.ZH_TW -> "色相"
            AppLanguage.JA -> "色相"
            AppLanguage.DE -> "Farbton"
            AppLanguage.ES -> "Matiz"
            AppLanguage.FR -> "Teinte"
            AppLanguage.ID -> "Rona"
            AppLanguage.IT -> "Tonalità"
            AppLanguage.PL -> "Odcień"
            AppLanguage.PT -> "Matiz"
            AppLanguage.KO -> "색상"
        }

    val customColorBrightnessLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Яркость"
            AppLanguage.EN -> "Brightness"
            AppLanguage.ZH_TW -> "亮度"
            AppLanguage.JA -> "明るさ"
            AppLanguage.DE -> "Helligkeit"
            AppLanguage.ES -> "Brillo"
            AppLanguage.FR -> "Luminosité"
            AppLanguage.ID -> "Kecerahan"
            AppLanguage.IT -> "Luminosità"
            AppLanguage.PL -> "Jasność"
            AppLanguage.PT -> "Brilho"
            AppLanguage.KO -> "밝기"
        }

    val customColorPreviewTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Предпросмотр акцента и свечения"
            AppLanguage.EN -> "Accent & Glow Preview"
            AppLanguage.ZH_TW -> "強調色與光暈預覽"
            AppLanguage.JA -> "アクセント＆グローのプレビュー"
            AppLanguage.DE -> "Vorschau für Akzent & Leuchten"
            AppLanguage.ES -> "Vista previa de acento y brillo"
            AppLanguage.FR -> "Aperçu de l'accent et du halo"
            AppLanguage.ID -> "Pratinjau Aksen & Cahaya"
            AppLanguage.IT -> "Anteprima accento e bagliore"
            AppLanguage.PL -> "Podgląd akcentu i poświaty"
            AppLanguage.PT -> "Prévia de destaque e brilho"
            AppLanguage.KO -> "강조 색상 및 글로우 미리보기"
        }

    fun formatStorageSize(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        return when {
            safeBytes < 1024L -> when (language) {
                AppLanguage.RU -> "$safeBytes Б"
                AppLanguage.FR -> "$safeBytes o"
                else -> "$safeBytes B"
            }
            safeBytes < 1024L * 1024L -> {
                val kb = String.format(java.util.Locale.US, "%.1f", safeBytes.toDouble() / 1024.0)
                when (language) {
                    AppLanguage.RU -> "$kb КБ"
                    AppLanguage.FR -> "$kb Ko"
                    else -> "$kb KB"
                }
            }
            safeBytes < 1024L * 1024L * 1024L -> {
                val mb = String.format(java.util.Locale.US, "%.2f", safeBytes.toDouble() / (1024.0 * 1024.0))
                formatMegabytes(mb)
            }
            else -> {
                val gb = String.format(java.util.Locale.US, "%.2f", safeBytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
                when (language) {
                    AppLanguage.RU -> "$gb ГБ"
                    AppLanguage.FR -> "$gb Go"
                    else -> "$gb GB"
                }
            }
        }
    }

    val clearLyricsConfirmTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Удалить сохранённые тексты?"
            AppLanguage.EN -> "Delete saved lyrics?"
            AppLanguage.ZH_TW -> "刪除已儲存的歌詞？"
            AppLanguage.JA -> "保存済みの歌詞を削除しますか？"
            AppLanguage.DE -> "Gespeicherte Liedtexte löschen?"
            AppLanguage.ES -> "¿Eliminar letras guardadas?"
            AppLanguage.FR -> "Supprimer les paroles enregistrées ?"
            AppLanguage.ID -> "Hapus lirik tersimpan?"
            AppLanguage.IT -> "Eliminare i testi salvati?"
            AppLanguage.PL -> "Usunąć zapisane teksty?"
            AppLanguage.PT -> "Excluir letras salvas?"
            AppLanguage.KO -> "저장된 가사를 삭제하시겠습니까?"
        }

    fun clearLyricsConfirmMessage(count: Int, formattedSize: String): String = when (language) {
        AppLanguage.RU -> "Будет удалено ${formatTracks(count)} ($formattedSize) из данных приложения."
        AppLanguage.EN -> "${formatTracks(count)} ($formattedSize) will be removed from app data."
        AppLanguage.ZH_TW -> "將從應用程式資料移除 ${formatTracks(count)}（$formattedSize）。"
        AppLanguage.JA -> "アプリデータから ${formatTracks(count)}（$formattedSize）を削除します。"
        AppLanguage.DE -> "${formatTracks(count)} ($formattedSize) werden aus den App-Daten gelöscht."
        AppLanguage.ES -> "Se eliminarán ${formatTracks(count)} ($formattedSize) de los datos de la aplicación."
        AppLanguage.FR -> "${formatTracks(count)} ($formattedSize) seront supprimés des données de l'application."
        AppLanguage.ID -> "${formatTracks(count)} ($formattedSize) akan dihapus dari data aplikasi."
        AppLanguage.IT -> "Verranno rimossi ${formatTracks(count)} ($formattedSize) dai dati dell'app."
        AppLanguage.PL -> "Z danych aplikacji zostanie usuniętych: ${formatTracks(count)} ($formattedSize)."
        AppLanguage.PT -> "${formatTracks(count)} ($formattedSize) serão removidos dos dados do aplicativo."
        AppLanguage.KO -> "앱 데이터에서 ${formatTracks(count)} ($formattedSize) 항목이 삭제됩니다."
    }

    val deleteLyricsShortButton: String
        get() = when (language) {
            AppLanguage.RU -> "Удалить"
            AppLanguage.EN -> "Delete"
            AppLanguage.ZH_TW -> "刪除"
            AppLanguage.JA -> "削除"
            AppLanguage.DE -> "Löschen"
            AppLanguage.ES -> "Eliminar"
            AppLanguage.FR -> "Supprimer"
            AppLanguage.ID -> "Hapus"
            AppLanguage.IT -> "Elimina"
            AppLanguage.PL -> "Usuń"
            AppLanguage.PT -> "Excluir"
            AppLanguage.KO -> "삭제"
        }

    fun goToArtistAction(artist: String): String = when (language) {
        AppLanguage.RU -> "Перейти к исполнителю: $artist"
        AppLanguage.EN -> "Go to artist: $artist"
        AppLanguage.ZH_TW -> "前往藝人：$artist"
        AppLanguage.JA -> "アーティストへ移動: $artist"
        AppLanguage.DE -> "Zu Künstler gehen: $artist"
        AppLanguage.ES -> "Ir al artista: $artist"
        AppLanguage.FR -> "Aller à l'artiste : $artist"
        AppLanguage.ID -> "Buka artis: $artist"
        AppLanguage.IT -> "Vai all'artista: $artist"
        AppLanguage.PL -> "Przejdź do wykonawcy: $artist"
        AppLanguage.PT -> "Ir para o artista: $artist"
        AppLanguage.KO -> "아티스트로 이동: $artist"
    }

    fun goToAlbumAction(album: String): String = when (language) {
        AppLanguage.RU -> "Перейти к альбому: $album"
        AppLanguage.EN -> "Go to album: $album"
        AppLanguage.ZH_TW -> "前往專輯：$album"
        AppLanguage.JA -> "アルバムへ移動: $album"
        AppLanguage.DE -> "Zu Album gehen: $album"
        AppLanguage.ES -> "Ir al álbum: $album"
        AppLanguage.FR -> "Aller à l'album : $album"
        AppLanguage.ID -> "Buka album: $album"
        AppLanguage.IT -> "Vai all'album: $album"
        AppLanguage.PL -> "Przejdź do albumu: $album"
        AppLanguage.PT -> "Ir para o álbum: $album"
        AppLanguage.KO -> "앨범으로 이동: $album"
    }

    fun goToPlaylistAction(playlist: String): String = when (language) {
        AppLanguage.RU -> "Перейти к плейлисту: $playlist"
        AppLanguage.EN -> "Go to playlist: $playlist"
        AppLanguage.ZH_TW -> "前往播放清單：$playlist"
        AppLanguage.JA -> "プレイリストへ移動: $playlist"
        AppLanguage.DE -> "Zu Playlist gehen: $playlist"
        AppLanguage.ES -> "Ir a la lista: $playlist"
        AppLanguage.FR -> "Aller à la playlist : $playlist"
        AppLanguage.ID -> "Buka daftar putar: $playlist"
        AppLanguage.IT -> "Vai alla playlist: $playlist"
        AppLanguage.PL -> "Przejdź do playlisty: $playlist"
        AppLanguage.PT -> "Ir para a playlist: $playlist"
        AppLanguage.KO -> "플레이리스트로 이동: $playlist"
    }

    fun queuePlayingFromAlbum(album: String): String = when (language) {
        AppLanguage.RU -> "Играет из альбома: $album"
        AppLanguage.EN -> "Playing from album: $album"
        AppLanguage.ZH_TW -> "正在播放專輯：$album"
        AppLanguage.JA -> "アルバムから再生中: $album"
        AppLanguage.DE -> "Wird von Album abgespielt: $album"
        AppLanguage.ES -> "Reproduciendo del álbum: $album"
        AppLanguage.FR -> "Lecture depuis l'album : $album"
        AppLanguage.ID -> "Memutar dari album: $album"
        AppLanguage.IT -> "In riproduzione dall'album: $album"
        AppLanguage.PL -> "Odtwarzanie z albumu: $album"
        AppLanguage.PT -> "Tocando do álbum: $album"
        AppLanguage.KO -> "앨범에서 재생 중: $album"
    }

    fun queuePlayingFromArtist(artist: String): String = when (language) {
        AppLanguage.RU -> "Играет от исполнителя: $artist"
        AppLanguage.EN -> "Playing from artist: $artist"
        AppLanguage.ZH_TW -> "正在播放藝人：$artist"
        AppLanguage.JA -> "アーティストから再生中: $artist"
        AppLanguage.DE -> "Wird von Künstler abgespielt: $artist"
        AppLanguage.ES -> "Reproduciendo del artista: $artist"
        AppLanguage.FR -> "Lecture depuis l'artiste : $artist"
        AppLanguage.ID -> "Memutar dari artis: $artist"
        AppLanguage.IT -> "In riproduzione dall'artista: $artist"
        AppLanguage.PL -> "Odtwarzanie od wykonawcy: $artist"
        AppLanguage.PT -> "Tocando do artista: $artist"
        AppLanguage.KO -> "아티스트에서 재생 중: $artist"
    }

    fun queuePlayingFromPlaylist(playlist: String): String = when (language) {
        AppLanguage.RU -> "Играет из плейлиста: $playlist"
        AppLanguage.EN -> "Playing from playlist: $playlist"
        AppLanguage.ZH_TW -> "正在播放播放清單：$playlist"
        AppLanguage.JA -> "プレイリストから再生中: $playlist"
        AppLanguage.DE -> "Wird von Playlist abgespielt: $playlist"
        AppLanguage.ES -> "Reproduciendo de la lista: $playlist"
        AppLanguage.FR -> "Lecture depuis la playlist : $playlist"
        AppLanguage.ID -> "Memutar dari daftar putar: $playlist"
        AppLanguage.IT -> "In riproduzione dalla playlist: $playlist"
        AppLanguage.PL -> "Odtwarzanie z playlisty: $playlist"
        AppLanguage.PT -> "Tocando da playlist: $playlist"
        AppLanguage.KO -> "플레이리스트에서 재생 중: $playlist"
    }

    val repeatContinueLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Продолжать"
            AppLanguage.EN -> "Continue"
            AppLanguage.ZH_TW -> "繼續播放"
            AppLanguage.JA -> "自動継続"
            AppLanguage.DE -> "Fortsetzen"
            AppLanguage.ES -> "Continuar"
            AppLanguage.FR -> "Continuer"
            AppLanguage.ID -> "Lanjutkan"
            AppLanguage.IT -> "Continua"
            AppLanguage.PL -> "Kontynuuj"
            AppLanguage.PT -> "Continuar"
            AppLanguage.KO -> "계속 재생"
        }

    val continueOptionsSheetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Продолжать воспроизведение"
            AppLanguage.EN -> "Continue playback"
            AppLanguage.ZH_TW -> "繼續播放設定"
            AppLanguage.JA -> "自動継続再生の設定"
            AppLanguage.DE -> "Wiedergabe fortsetzen"
            AppLanguage.ES -> "Continuar reproducción"
            AppLanguage.FR -> "Continuer la lecture"
            AppLanguage.ID -> "Lanjutkan pemutaran"
            AppLanguage.IT -> "Continua riproduzione"
            AppLanguage.PL -> "Kontynuuj odtwarzanie"
            AppLanguage.PT -> "Continuar reprodução"
            AppLanguage.KO -> "계속 재생 설정"
        }

    val continueFilter1Title: String
        get() = when (language) {
            AppLanguage.RU -> "Как продолжать воспроизведение из медиатеки"
            AppLanguage.EN -> "How to continue playback from library"
            AppLanguage.ZH_TW -> "如何從媒體庫繼續播放"
            AppLanguage.JA -> "ライブラリからの継続方法"
            AppLanguage.DE -> "Wie aus der Mediathek fortgesetzt wird"
            AppLanguage.ES -> "Cómo continuar desde la biblioteca"
            AppLanguage.FR -> "Comment continuer depuis la bibliothèque"
            AppLanguage.ID -> "Cara melanjutkan dari pustaka"
            AppLanguage.IT -> "Come continuare dalla libreria"
            AppLanguage.PL -> "Jak kontynuować z biblioteki"
            AppLanguage.PT -> "Como continuar da biblioteca"
            AppLanguage.KO -> "라이브러리에서 계속 재생하는 방법"
        }

    val continueFilter2Title: String
        get() = when (language) {
            AppLanguage.RU -> "Когда закончится и эта очередь"
            AppLanguage.EN -> "When this queue also ends"
            AppLanguage.ZH_TW -> "當此佇列也結束時"
            AppLanguage.JA -> "このキューも終了したとき"
            AppLanguage.DE -> "Wenn auch diese Warteschlange endet"
            AppLanguage.ES -> "Cuando termine también esta cola"
            AppLanguage.FR -> "Lorsque cette file se termine aussi"
            AppLanguage.ID -> "Saat antrean ini juga berakhir"
            AppLanguage.IT -> "Quando termina anche questa coda"
            AppLanguage.PL -> "Gdy skończy się również ta kolejka"
            AppLanguage.PT -> "Quando esta fila também terminar"
            AppLanguage.KO -> "이 대기열도 끝났을 때"
        }

    fun continueStrategyLabel(strategy: com.dentarune.player.data.model.ContinueMatchStrategy): String = when (strategy) {
        com.dentarune.player.data.model.ContinueMatchStrategy.SAME_ARTISTS -> when (language) {
            AppLanguage.RU -> "Те же авторы"
            AppLanguage.EN -> "Same artists"
            AppLanguage.ZH_TW -> "相同藝人"
            AppLanguage.JA -> "同じアーティスト"
            AppLanguage.DE -> "Dieselben Künstler"
            AppLanguage.ES -> "Mismos artistas"
            AppLanguage.FR -> "Mêmes artistes"
            AppLanguage.ID -> "Artis yang sama"
            AppLanguage.IT -> "Stessi artisti"
            AppLanguage.PL -> "Ci sami wykonawcy"
            AppLanguage.PT -> "Mesmos artistas"
            AppLanguage.KO -> "같은 아티스트"
        }
        com.dentarune.player.data.model.ContinueMatchStrategy.ALL_LIBRARY -> when (language) {
            AppLanguage.RU -> "Все треки из медиатеки"
            AppLanguage.EN -> "All tracks from library"
            AppLanguage.ZH_TW -> "媒體庫中的所有曲目"
            AppLanguage.JA -> "ライブラリ内のすべての曲"
            AppLanguage.DE -> "Alle Titel aus der Mediathek"
            AppLanguage.ES -> "Todas las pistas de la biblioteca"
            AppLanguage.FR -> "Tous les titres de la bibliothèque"
            AppLanguage.ID -> "Semua lagu dari pustaka"
            AppLanguage.IT -> "Tutti i brani della libreria"
            AppLanguage.PL -> "Wszystkie utwory z biblioteki"
            AppLanguage.PT -> "Todas as faixas da biblioteca"
            AppLanguage.KO -> "라이브러리의 모든 곡"
        }
        com.dentarune.player.data.model.ContinueMatchStrategy.SAME_GENRES -> when (language) {
            AppLanguage.RU -> "Те же жанры"
            AppLanguage.EN -> "Same genres"
            AppLanguage.ZH_TW -> "相同曲風"
            AppLanguage.JA -> "同じジャンル"
            AppLanguage.DE -> "Dieselben Genres"
            AppLanguage.ES -> "Mismos géneros"
            AppLanguage.FR -> "Mêmes genres"
            AppLanguage.ID -> "Genre yang sama"
            AppLanguage.IT -> "Stessi generi"
            AppLanguage.PL -> "Te same gatunki"
            AppLanguage.PT -> "Mesmos gêneros"
            AppLanguage.KO -> "같은 장르"
        }
    }

    fun continueExhaustedLabel(action: com.dentarune.player.data.model.ContinueExhaustedAction): String = when (action) {
        com.dentarune.player.data.model.ContinueExhaustedAction.REPEAT_COMBINED_QUEUE -> when (language) {
            AppLanguage.RU -> "Повторить всю очередь (исходную + добавленные)"
            AppLanguage.EN -> "Repeat entire combined queue"
            AppLanguage.ZH_TW -> "重複全部佇列（原始 + 新增）"
            AppLanguage.JA -> "結合されたキュー全体をリピート"
            AppLanguage.DE -> "Gesamte kombinierte Warteschlange wiederholen"
            AppLanguage.ES -> "Repetir toda la cola combinada"
            AppLanguage.FR -> "Répéter toute la file combinée"
            AppLanguage.ID -> "Ulangi seluruh antrean gabungan"
            AppLanguage.IT -> "Ripeti l'intera coda combinata"
            AppLanguage.PL -> "Powtórz całą połączoną kolejkę"
            AppLanguage.PT -> "Repetir toda a fila combinada"
            AppLanguage.KO -> "전체 결합 대기열 반복"
        }
        com.dentarune.player.data.model.ContinueExhaustedAction.REPEAT_ORIGINAL_QUEUE -> when (language) {
            AppLanguage.RU -> "Повторить только исходную очередь"
            AppLanguage.EN -> "Repeat original queue only"
            AppLanguage.ZH_TW -> "僅重複原始佇列"
            AppLanguage.JA -> "元のキューのみをリピート"
            AppLanguage.DE -> "Nur ursprüngliche Warteschlange wiederholen"
            AppLanguage.ES -> "Repetir solo la cola original"
            AppLanguage.FR -> "Répéter uniquement la file d'origine"
            AppLanguage.ID -> "Ulangi antrean asli saja"
            AppLanguage.IT -> "Ripeti solo la coda originale"
            AppLanguage.PL -> "Powtórz tylko pierwotną kolejkę"
            AppLanguage.PT -> "Repetir apenas a fila original"
            AppLanguage.KO -> "원래 대기열만 반복"
        }
        com.dentarune.player.data.model.ContinueExhaustedAction.RESHUFFLE_LIBRARY -> when (language) {
            AppLanguage.RU -> "Перемешать медиатеку заново и продолжать"
            AppLanguage.EN -> "Reshuffle library and keep playing"
            AppLanguage.ZH_TW -> "重新隨機排列媒體庫並繼續播放"
            AppLanguage.JA -> "ライブラリを再シャッフルして継続"
            AppLanguage.DE -> "Mediathek neu mischen und weiterspielen"
            AppLanguage.ES -> "Reordenar biblioteca y seguir reproduciendo"
            AppLanguage.FR -> "Remélanger la bibliothèque et continuer"
            AppLanguage.ID -> "Acak ulang pustaka dan terus putar"
            AppLanguage.IT -> "Rimescola libreria e continua"
            AppLanguage.PL -> "Przemieszaj bibliotekę i graj dalej"
            AppLanguage.PT -> "Reembaralhar biblioteca e continuar"
            AppLanguage.KO -> "라이브러리 다시 섞고 계속 재생"
        }
        com.dentarune.player.data.model.ContinueExhaustedAction.STOP_PLAYBACK -> when (language) {
            AppLanguage.RU -> "Остановить воспроизведение"
            AppLanguage.EN -> "Stop playback"
            AppLanguage.ZH_TW -> "停止播放"
            AppLanguage.JA -> "再生を停止"
            AppLanguage.DE -> "Wiedergabe stoppen"
            AppLanguage.ES -> "Detener reproducción"
            AppLanguage.FR -> "Arrêter la lecture"
            AppLanguage.ID -> "Hentikan pemutaran"
            AppLanguage.IT -> "Interrompi riproduzione"
            AppLanguage.PL -> "Zatrzymaj odtwarzanie"
            AppLanguage.PT -> "Parar reprodução"
            AppLanguage.KO -> "재생 중지"
        }
    }

    val sleepTimerCustomLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Своё время"
            AppLanguage.EN -> "Custom time"
            AppLanguage.ZH_TW -> "自訂時間"
            AppLanguage.JA -> "カスタム時間"
            AppLanguage.DE -> "Eigene Zeit"
            AppLanguage.ES -> "Tiempo personalizado"
            AppLanguage.FR -> "Durée personnalisée"
            AppLanguage.ID -> "Waktu khusus"
            AppLanguage.IT -> "Tempo personalizzato"
            AppLanguage.PL -> "Własny czas"
            AppLanguage.PT -> "Tempo personalizado"
            AppLanguage.KO -> "직접 설정"
        }

    val sleepTimerMinutesInputLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Минуты (1–720)"
            AppLanguage.EN -> "Minutes (1–720)"
            AppLanguage.ZH_TW -> "分鐘 (1–720)"
            AppLanguage.JA -> "分 (1–720)"
            AppLanguage.DE -> "Minuten (1–720)"
            AppLanguage.ES -> "Minutos (1–720)"
            AppLanguage.FR -> "Minutes (1–720)"
            AppLanguage.ID -> "Menit (1–720)"
            AppLanguage.IT -> "Minuti (1–720)"
            AppLanguage.PL -> "Minuty (1–720)"
            AppLanguage.PT -> "Minutos (1–720)"
            AppLanguage.KO -> "분 (1–720)"
        }

    val sleepTimerSetButton: String
        get() = when (language) {
            AppLanguage.RU -> "Установить"
            AppLanguage.EN -> "Set timer"
            AppLanguage.ZH_TW -> "設定"
            AppLanguage.JA -> "設定する"
            AppLanguage.DE -> "Festlegen"
            AppLanguage.ES -> "Establecer"
            AppLanguage.FR -> "Définir"
            AppLanguage.ID -> "Atur"
            AppLanguage.IT -> "Imposta"
            AppLanguage.PL -> "Ustaw"
            AppLanguage.PT -> "Definir"
            AppLanguage.KO -> "설정"
        }

    val viewModeListLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Построчно"
            AppLanguage.EN -> "List"
            AppLanguage.ZH_TW -> "清單"
            AppLanguage.JA -> "リスト"
            AppLanguage.DE -> "Liste"
            AppLanguage.ES -> "Lista"
            AppLanguage.FR -> "Liste"
            AppLanguage.ID -> "Daftar"
            AppLanguage.IT -> "Elenco"
            AppLanguage.PL -> "Lista"
            AppLanguage.PT -> "Lista"
            AppLanguage.KO -> "목록"
        }

    val viewModeGridLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Квадратами"
            AppLanguage.EN -> "Grid"
            AppLanguage.ZH_TW -> "網格"
            AppLanguage.JA -> "グリッド"
            AppLanguage.DE -> "Raster"
            AppLanguage.ES -> "Cuadrícula"
            AppLanguage.FR -> "Grille"
            AppLanguage.ID -> "Kotak"
            AppLanguage.IT -> "Griglia"
            AppLanguage.PL -> "Siatka"
            AppLanguage.PT -> "Grade"
            AppLanguage.KO -> "격자"
        }

    fun gridColumnsOptionLabel(cols: Int): String = when (language) {
        AppLanguage.RU -> "$cols в строке"
        AppLanguage.EN -> "$cols per row"
        AppLanguage.ZH_TW -> "每列 $cols 個"
        AppLanguage.JA -> "1行に $cols 個"
        AppLanguage.DE -> "$cols pro Zeile"
        AppLanguage.ES -> "$cols por fila"
        AppLanguage.FR -> "$cols par ligne"
        AppLanguage.ID -> "$cols per baris"
        AppLanguage.IT -> "$cols per riga"
        AppLanguage.PL -> "$cols w rzędzie"
        AppLanguage.PT -> "$cols por linha"
        AppLanguage.KO -> "한 줄에 ${cols}개"
    }

    val infiniteCoverEffectTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Эффект бесконечной обложки"
            AppLanguage.EN -> "Infinite Cover Effect"
            AppLanguage.ZH_TW -> "無限封面效果"
            AppLanguage.JA -> "無限ジャケット効果"
            AppLanguage.DE -> "Unendlicher Cover-Effekt"
            AppLanguage.ES -> "Efecto de portada infinita"
            AppLanguage.FR -> "Effet de pochette infinie"
            AppLanguage.ID -> "Efek Sampul Tak Terbatas"
            AppLanguage.IT -> "Effetto copertina infinita"
            AppLanguage.PL -> "Efekt nieskończonej okładki"
            AppLanguage.PT -> "Efeito de capa infinita"
            AppLanguage.KO -> "무한 앨범 커버 효과"
        }

    val infiniteCoverEffectSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Плавное растворение краёв обложки в фоне плеера"
            AppLanguage.EN -> "Smoothly dissolve cover edges into the player background"
            AppLanguage.ZH_TW -> "將封面邊緣平滑融入播放器背景"
            AppLanguage.JA -> "ジャケットの端をプレーヤーの背景に滑らかに溶け込ませる"
            AppLanguage.DE -> "Cover-Ränder sanft im Player-Hintergrund auflösen"
            AppLanguage.ES -> "Fundir suavemente los bordes de la portada en el fondo del reproductor"
            AppLanguage.FR -> "Fondre doucement les bords de la pochette dans l'arrière-plan du lecteur"
            AppLanguage.ID -> "Leburkan tepi sampul secara halus ke latar belakang pemutar"
            AppLanguage.IT -> "Sfuma delicatamente i bordi della copertina nello sfondo del lettore"
            AppLanguage.PL -> "Płynne wtapianie krawędzi okładki w tło odtwarzacza"
            AppLanguage.PT -> "Dissolver suavemente as bordas da capa no fundo do reprodutor"
            AppLanguage.KO -> "커버 가장자리를 플레이어 배경에 자연스럽게 녹아들게 함"
        }

    val lyricsDataStorageHint: String
        get() = when (language) {
            AppLanguage.RU -> "Хранятся в данных приложения; очистка кэша в настройках Android их не удаляет"
            AppLanguage.EN -> "Stored in app data; clearing cache in Android settings does not delete them"
            AppLanguage.ZH_TW -> "儲存在應用程式資料中；在 Android 設定中清除快取不會將其刪除"
            AppLanguage.JA -> "アプリデータに保存されます（Android設定のキャッシュ消去では削除されません）"
            AppLanguage.DE -> "In den App-Daten gespeichert; das Leeren des Caches in den Android-Einstellungen löscht sie nicht"
            AppLanguage.ES -> "Se guardan en los datos de la aplicación; borrar la caché en los ajustes de Android no las elimina"
            AppLanguage.FR -> "Stockées dans les données de l'application ; vider le cache dans les paramètres Android ne les supprime pas"
            AppLanguage.ID -> "Disimpan dalam data aplikasi; menghapus cache di pengaturan Android tidak akan menghapusnya"
            AppLanguage.IT -> "Salvati nei dati dell'app; svuotare la cache nelle impostazioni di Android non li elimina"
            AppLanguage.PL -> "Przechowywane w danych aplikacji; wyczyszczenie pamięci podręcznej w ustawieniach Androida ich nie usuwa"
            AppLanguage.PT -> "Armazenadas nos dados do aplicativo; limpar o cache nas configurações do Android não as remove"
            AppLanguage.KO -> "앱 데이터에 저장되며 Android 설정에서 캐시를 지워도 삭제되지 않습니다"
        }

    val retryNotFoundLyricsButton: String
        get() = when (language) {
            AppLanguage.RU -> "Повторить поиск для ненайденных"
            AppLanguage.EN -> "Retry search for missing lyrics"
            AppLanguage.ZH_TW -> "重新搜尋未找到的歌詞"
            AppLanguage.JA -> "未検出の歌詞を再検索"
            AppLanguage.DE -> "Suche für nicht gefundene wiederholen"
            AppLanguage.ES -> "Reintentar búsqueda de no encontradas"
            AppLanguage.FR -> "Relancer la recherche des introuvables"
            AppLanguage.ID -> "Coba cari lagi lirik yang belum ditemukan"
            AppLanguage.IT -> "Ripeti ricerca per i testi non trovati"
            AppLanguage.PL -> "Ponów wyszukiwanie nieznalezionych"
            AppLanguage.PT -> "Repetir busca das não encontradas"
            AppLanguage.KO -> "찾지 못한 가사 다시 검색"
        }

    val notifLyricsRetryReset: String
        get() = when (language) {
            AppLanguage.RU -> "Сброшен список ненайденных текстов — запущен повторный поиск"
            AppLanguage.EN -> "Reset not-found lyrics list — retrying search"
            AppLanguage.ZH_TW -> "已重設未找到的歌詞清單 — 開始重新搜尋"
            AppLanguage.JA -> "未検出リストをリセットして再検索を開始しました"
            AppLanguage.DE -> "Liste nicht gefundener Liedtexte zurückgesetzt — erneute Suche gestartet"
            AppLanguage.ES -> "Lista de letras no encontradas restablecida — reintentando búsqueda"
            AppLanguage.FR -> "Liste des paroles introuvables réinitialisée — nouvelle recherche lancée"
            AppLanguage.ID -> "Daftar lirik belum ditemukan direset — memulai pencarian ulang"
            AppLanguage.IT -> "Elenco testi non trovati ripristinato — nuova ricerca avviata"
            AppLanguage.PL -> "Zresetowano listę nieznalezionych tekstów — ponowne wyszukiwanie"
            AppLanguage.PT -> "Lista de letras não encontradas redefinida — repetindo busca"
            AppLanguage.KO -> "미발견 가사 목록 초기화됨 — 다시 검색 시작"
        }

    val lyricsPreloadWaitingNetwork: String
        get() = when (language) {
            AppLanguage.RU -> "Ожидание сети / условий…"
            AppLanguage.EN -> "Waiting for network / conditions…"
            AppLanguage.ZH_TW -> "等待網路 / 條件…"
            AppLanguage.JA -> "ネットワーク / 条件を待機中…"
            AppLanguage.DE -> "Warten auf Netzwerk / Bedingungen…"
            AppLanguage.ES -> "Esperando red / condiciones…"
            AppLanguage.FR -> "En attente du réseau / des conditions…"
            AppLanguage.ID -> "Menunggu jaringan / kondisi…"
            AppLanguage.IT -> "In attesa della rete / condizioni…"
            AppLanguage.PL -> "Oczekiwanie na sieć / warunki…"
            AppLanguage.PT -> "Aguardando rede / condições…"
            AppLanguage.KO -> "네트워크 / 조건 대기 중…"
        }

    val notifLyricsAllAlreadyLoaded: String
        get() = when (language) {
            AppLanguage.RU -> "Все тексты уже загружены"
            AppLanguage.EN -> "All lyrics are already downloaded"
            AppLanguage.ZH_TW -> "所有歌詞皆已下載"
            AppLanguage.JA -> "すべての歌詞が保存済みです"
            AppLanguage.DE -> "Alle Liedtexte sind bereits gespeichert"
            AppLanguage.ES -> "Todas las letras ya están descargadas"
            AppLanguage.FR -> "Toutes les paroles sont déjà enregistrées"
            AppLanguage.ID -> "Semua lirik sudah diunduh"
            AppLanguage.IT -> "Tutti i testi sono già stati scaricati"
            AppLanguage.PL -> "Wszystkie teksty są już pobrane"
            AppLanguage.PT -> "Todas as letras já estão salvas"
            AppLanguage.KO -> "모든 가사가 이미 저장되어 있습니다"
        }

    val notifLyricsNoTracksAccess: String
        get() = when (language) {
            AppLanguage.RU -> "Не удалось получить список треков (проверьте доступ к аудио)"
            AppLanguage.EN -> "Could not load track list (check audio access permission)"
            AppLanguage.ZH_TW -> "無法取得曲目清單（請檢查音訊存取權限）"
            AppLanguage.JA -> "曲リストを取得できませんでした（音声アクセス権限を確認してください）"
            AppLanguage.DE -> "Titelliste konnte nicht geladen werden (Audiozugriff prüfen)"
            AppLanguage.ES -> "No se pudo obtener la lista de pistas (comprueba el permiso de audio)"
            AppLanguage.FR -> "Impossible d'obtenir la liste des titres (vérifiez l'accès audio)"
            AppLanguage.ID -> "Tidak dapat memuat daftar lagu (periksa izin akses audio)"
            AppLanguage.IT -> "Impossibile ottenere l'elenco dei brani (verifica l'accesso audio)"
            AppLanguage.PL -> "Nie udało się pobrać listy utworów (sprawdź dostęp do audio)"
            AppLanguage.PT -> "Não foi possível obter a lista de faixas (verifique o acesso ao áudio)"
            AppLanguage.KO -> "곡 목록을 가져올 수 없습니다 (오디오 접근 권한을 확인하세요)"
        }

    val notifLyricsNoNetwork: String
        get() = when (language) {
            AppLanguage.RU -> "Нет подключения к сети"
            AppLanguage.EN -> "No network connection"
            AppLanguage.ZH_TW -> "無網路連線"
            AppLanguage.JA -> "ネットワーク接続がありません"
            AppLanguage.DE -> "Keine Netzwerkverbindung"
            AppLanguage.ES -> "Sin conexión a la red"
            AppLanguage.FR -> "Aucune connexion réseau"
            AppLanguage.ID -> "Tidak ada koneksi jaringan"
            AppLanguage.IT -> "Nessuna connessione di rete"
            AppLanguage.PL -> "Brak połączenia z siecią"
            AppLanguage.PT -> "Sem conexão de rede"
            AppLanguage.KO -> "네트워크 연결 없음"
        }

    val notifLyricsMobileDataWarning: String
        get() = when (language) {
            AppLanguage.RU -> "Проверка запущена через мобильную сеть"
            AppLanguage.EN -> "Lyrics check started over mobile network"
            AppLanguage.ZH_TW -> "已透過行動網路開始檢查歌詞"
            AppLanguage.JA -> "モバイルネットワーク経由で歌詞の確認を開始しました"
            AppLanguage.DE -> "Prüfung über mobiles Netzwerk gestartet"
            AppLanguage.ES -> "Comprobación iniciada mediante datos móviles"
            AppLanguage.FR -> "Vérification lancée via le réseau mobile"
            AppLanguage.ID -> "Pemeriksaan dimulai melalui jaringan seluler"
            AppLanguage.IT -> "Verifica avviata tramite rete mobile"
            AppLanguage.PL -> "Sprawdzanie uruchomione przez sieć komórkową"
            AppLanguage.PT -> "Verificação iniciada via rede móvel"
            AppLanguage.KO -> "모바일 네트워크를 통해 가사 확인을 시작했습니다"
        }

    val lyricsDownloadErrorNotifTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Ошибка загрузки текстов"
            AppLanguage.EN -> "Lyrics download error"
            AppLanguage.ZH_TW -> "歌詞下載錯誤"
            AppLanguage.JA -> "歌詞のダウンロードエラー"
            AppLanguage.DE -> "Fehler beim Songtext-Download"
            AppLanguage.ES -> "Error al descargar letras"
            AppLanguage.FR -> "Erreur de téléchargement des paroles"
            AppLanguage.ID -> "Kesalahan unduhan lirik"
            AppLanguage.IT -> "Errore download testi"
            AppLanguage.PL -> "Błąd pobierania tekstów"
            AppLanguage.PT -> "Erro ao baixar letras"
            AppLanguage.KO -> "가사 다운로드 오류"
        }

    val lyricsDownloadErrorNotifText: String
        get() = when (language) {
            AppLanguage.RU -> "Не удалось завершить проверку текстов. Проверьте сеть и попробуйте снова."
            AppLanguage.EN -> "Could not complete lyrics check. Check your connection and try again."
            AppLanguage.ZH_TW -> "無法完成歌詞檢查，請檢查網路連線後重試。"
            AppLanguage.JA -> "歌詞の確認を完了できませんでした。通信環境を確認して再試行してください。"
            AppLanguage.DE -> "Liedtext-Prüfung fehlgeschlagen. Bitte Verbindung prüfen und erneut versuchen."
            AppLanguage.ES -> "No se pudo completar la comprobación. Revisa tu conexión e inténtalo de nuevo."
            AppLanguage.FR -> "Impossible de terminer la vérification. Vérifiez votre connexion et réessayez."
            AppLanguage.ID -> "Tidak dapat menyelesaikan pemeriksaan lirik. Periksa koneksi dan coba lagi."
            AppLanguage.IT -> "Impossibile completare la verifica dei testi. Controlla la rete e riprova."
            AppLanguage.PL -> "Nie udało się zakończyć sprawdzania tekstów. Sprawdź sieć i spróbuj ponownie."
            AppLanguage.PT -> "Não foi possível concluir a verificação. Verifique a conexão e tente novamente."
            AppLanguage.KO -> "가사 확인을 완료하지 못했습니다. 네트워크를 확인하고 다시 시도하세요."
        }

    val notifLyricsDeletedSuccess: String
        get() = when (language) {
            AppLanguage.RU -> "Сохранённые тексты удалены"
            AppLanguage.EN -> "Saved lyrics deleted"
            AppLanguage.ZH_TW -> "已刪除儲存的歌詞"
            AppLanguage.JA -> "保存済みの歌詞を削除しました"
            AppLanguage.DE -> "Gespeicherte Liedtexte gelöscht"
            AppLanguage.ES -> "Letras guardadas eliminadas"
            AppLanguage.FR -> "Paroles enregistrées supprimées"
            AppLanguage.ID -> "Lirik tersimpan dihapus"
            AppLanguage.IT -> "Testi salvati eliminati"
            AppLanguage.PL -> "Usunięto zapisane teksty"
            AppLanguage.PT -> "Letras salvas excluídas"
            AppLanguage.KO -> "저장된 가사가 삭제되었습니다"
        }

    val autoDownloadNewLyricsTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Автоматически загружать недостающие тексты"
            AppLanguage.EN -> "Auto-download missing lyrics"
            AppLanguage.ZH_TW -> "自動下載缺少的歌詞"
            AppLanguage.JA -> "未保存の歌詞を自動ダウンロード"
            AppLanguage.DE -> "Fehlende Liedtexte automatisch laden"
            AppLanguage.ES -> "Descargar automáticamente las letras faltantes"
            AppLanguage.FR -> "Télécharger automatiquement les paroles manquantes"
            AppLanguage.ID -> "Unduh otomatis lirik yang belum ada"
            AppLanguage.IT -> "Scarica automaticamente i testi mancanti"
            AppLanguage.PL -> "Automatycznie pobieraj brakujące teksty"
            AppLanguage.PT -> "Baixar automaticamente as letras ausentes"
            AppLanguage.KO -> "없는 가사 자동 다운로드"
        }

    val autoDownloadNewLyricsSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Автоматически загружает недостающие тексты ночью при зарядке и Wi-Fi. Не чаще нужного: ненайденные проверяются всё реже"
            AppLanguage.EN -> "Automatically downloads missing lyrics overnight while charging on Wi-Fi. Not-found tracks are rechecked progressively less often"
            AppLanguage.ZH_TW -> "夜間充電並連接 Wi-Fi 時自動下載缺少的歌詞。找不到歌詞的曲目會逐步降低重試頻率"
            AppLanguage.JA -> "夜間の充電中およびWi-Fi接続時に不足している歌詞を自動取得します。見つからない曲は徐々に再確認の間隔を広げます"
            AppLanguage.DE -> "Lädt fehlende Liedtexte nachts beim Laden im WLAN automatisch herunter. Nicht gefundene Titel werden immer seltener erneut geprüft"
            AppLanguage.ES -> "Descarga automáticamente las letras faltantes por la noche al cargar con Wi-Fi. Las no encontradas se comprueban cada vez con menos frecuencia"
            AppLanguage.FR -> "Télécharge automatiquement les paroles manquantes la nuit en charge et en Wi-Fi. Les introuvables sont revérifiées de moins en moins souvent"
            AppLanguage.ID -> "Mengunduh lirik yang belum ada secara otomatis di malam hari saat mengisi daya dan terhubung ke Wi-Fi. Lagu yang tidak ditemukan diperiksa semakin jarang"
            AppLanguage.IT -> "Scarica automaticamente i testi mancanti di notte in carica e sotto Wi-Fi. I brani non trovati vengono ricontrollati sempre meno spesso"
            AppLanguage.PL -> "Automatycznie pobiera brakujące teksty w nocy podczas ładowania i przez Wi-Fi. Nieznalezione utwory są sprawdzane coraz rzadziej"
            AppLanguage.PT -> "Baixa automaticamente as letras ausentes à noite durante o carregamento no Wi-Fi. Faixas não encontradas são verificadas cada vez com menos frequência"
            AppLanguage.KO -> "야간 충전 및 Wi-Fi 연결 시 부족한 가사를 자동으로 다운로드합니다. 찾지 못한 곡은 점차 확인 주기를 늘려 배터리를 절약합니다"
        }

    val autoDownloadWifiOnlyTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Только по Wi-Fi"
            AppLanguage.EN -> "Wi-Fi only"
            AppLanguage.ZH_TW -> "僅限 Wi-Fi"
            AppLanguage.JA -> "Wi-Fi接続時のみ"
            AppLanguage.DE -> "Nur über WLAN"
            AppLanguage.ES -> "Solo por Wi-Fi"
            AppLanguage.FR -> "Wi-Fi uniquement"
            AppLanguage.ID -> "Hanya Wi-Fi"
            AppLanguage.IT -> "Solo tramite Wi-Fi"
            AppLanguage.PL -> "Tylko przez Wi-Fi"
            AppLanguage.PT -> "Apenas via Wi-Fi"
            AppLanguage.KO -> "Wi-Fi에서만"
        }

    val autoDownloadChargingIdleOnlyTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Загружать только при зарядке и простое (рекомендуется)"
            AppLanguage.EN -> "Download only while charging and idle (recommended)"
            AppLanguage.ZH_TW -> "僅在充電與閒置時下載（建議）"
            AppLanguage.JA -> "充電中およびアイドル時のみダウンロード（推奨）"
            AppLanguage.DE -> "Nur beim Laden und im Ruhezustand herunterladen (empfohlen)"
            AppLanguage.ES -> "Descargar solo al cargar y en reposo (recomendado)"
            AppLanguage.FR -> "Télécharger uniquement en charge et au repos (recommandé)"
            AppLanguage.ID -> "Unduh hanya saat mengisi daya dan diam (disarankan)"
            AppLanguage.IT -> "Scarica solo in carica e inattivo (consigliato)"
            AppLanguage.PL -> "Pobieraj tylko podczas ładowania i bezczynności (zalecane)"
            AppLanguage.PT -> "Baixar apenas carregando e em repouso (recomendado)"
            AppLanguage.KO -> "충전 및 유휴 상태에서만 다운로드 (권장)"
        }

    fun lyricsLookupStateSummary(
        found: Int,
        awaitingRetry: Int,
        abandoned: Int,
        manualSelected: Int = -1
    ): String {
        if (manualSelected >= 0) {
            return when (language) {
                AppLanguage.RU -> "Найдено $found, ожидают повторной проверки $awaitingRetry, заброшено $abandoned, выбрано вручную $manualSelected"
                AppLanguage.EN -> "Found $found, awaiting retry $awaitingRetry, abandoned $abandoned, selected manually $manualSelected"
                AppLanguage.ZH_TW -> "已找到 $found，等待重試 $awaitingRetry，已擱置 $abandoned，手動選擇 $manualSelected"
                AppLanguage.JA -> "検出 $found、再確認待ち $awaitingRetry、除外済み $abandoned、手動選択 $manualSelected"
                AppLanguage.DE -> "Gefunden $found, warten auf erneute Prüfung $awaitingRetry, aufgegeben $abandoned, manuell ausgewählt $manualSelected"
                AppLanguage.ES -> "Encontradas $found, pendientes de reintento $awaitingRetry, descartadas $abandoned, elegidas manualmente $manualSelected"
                AppLanguage.FR -> "Trouvées $found, en attente de nouvel essai $awaitingRetry, abandonnées $abandoned, choisies manuellement $manualSelected"
                AppLanguage.ID -> "Ditemukan $found, menunggu coba lagi $awaitingRetry, diabaikan $abandoned, dipilih manual $manualSelected"
                AppLanguage.IT -> "Trovati $found, in attesa di nuovo controllo $awaitingRetry, abbandonati $abandoned, scelti manualmente $manualSelected"
                AppLanguage.PL -> "Znaleziono $found, oczekuje na ponowne sprawdzenie $awaitingRetry, porzucono $abandoned, wybrano ręcznie $manualSelected"
                AppLanguage.PT -> "Encontradas $found, aguardando nova verificação $awaitingRetry, abandonadas $abandoned, escolhidas manualmente $manualSelected"
                AppLanguage.KO -> "찾음 $found, 재확인 대기 $awaitingRetry, 제외됨 $abandoned, 수동 선택 $manualSelected"
            }
        }
        return when (language) {
            AppLanguage.RU -> "Найдено $found, ожидают повторной проверки $awaitingRetry, заброшено $abandoned"
            AppLanguage.EN -> "Found $found, awaiting retry $awaitingRetry, abandoned $abandoned"
            AppLanguage.ZH_TW -> "已找到 $found，等待重試 $awaitingRetry，已擱置 $abandoned"
            AppLanguage.JA -> "検出 $found、再確認待ち $awaitingRetry、除外済み $abandoned"
            AppLanguage.DE -> "Gefunden $found, warten auf erneute Prüfung $awaitingRetry, aufgegeben $abandoned"
            AppLanguage.ES -> "Encontradas $found, pendientes de reintento $awaitingRetry, descartadas $abandoned"
            AppLanguage.FR -> "Trouvées $found, en attente de nouvel essai $awaitingRetry, abandonnées $abandoned"
            AppLanguage.ID -> "Ditemukan $found, menunggu coba lagi $awaitingRetry, diabaikan $abandoned"
            AppLanguage.IT -> "Trovati $found, in attesa di nuovo controllo $awaitingRetry, abbandonati $abandoned"
            AppLanguage.PL -> "Znaleziono $found, oczekuje na ponowne sprawdzenie $awaitingRetry, porzucono $abandoned"
            AppLanguage.PT -> "Encontradas $found, aguardando nova verificação $awaitingRetry, abandonadas $abandoned"
            AppLanguage.KO -> "찾음 $found, 재확인 대기 $awaitingRetry, 제외됨 $abandoned"
        }
    }

    val retryAbandonedLyricsButton: String
        get() = when (language) {
            AppLanguage.RU -> "Проверить и заброшенные"
            AppLanguage.EN -> "Check abandoned too"
            AppLanguage.ZH_TW -> "同時檢查已擱置曲目"
            AppLanguage.JA -> "除外済みの曲も再確認"
            AppLanguage.DE -> "Auch aufgegebene prüfen"
            AppLanguage.ES -> "Comprobar también descartadas"
            AppLanguage.FR -> "Vérifier aussi les abandonnées"
            AppLanguage.ID -> "Periksa juga yang diabaikan"
            AppLanguage.IT -> "Controlla anche gli abbandonati"
            AppLanguage.PL -> "Sprawdź też porzucone"
            AppLanguage.PT -> "Verificar também abandonadas"
            AppLanguage.KO -> "제외된 곡도 다시 확인"
        }

    fun lyricsRunStopReasonLabel(reasonCode: String): String = when (reasonCode) {
        "TRACK_LIMIT" -> when (language) {
            AppLanguage.RU -> "лимит треков"
            AppLanguage.EN -> "track limit"
            AppLanguage.ZH_TW -> "曲目上限"
            AppLanguage.JA -> "曲数上限"
            AppLanguage.DE -> "Titellimit"
            AppLanguage.ES -> "límite de pistas"
            AppLanguage.FR -> "limite de titres"
            AppLanguage.ID -> "batas lagu"
            AppLanguage.IT -> "limite brani"
            AppLanguage.PL -> "limit utworów"
            AppLanguage.PT -> "limite de faixas"
            AppLanguage.KO -> "곡 수 제한"
        }
        "TIME_LIMIT" -> when (language) {
            AppLanguage.RU -> "лимит времени"
            AppLanguage.EN -> "time limit"
            AppLanguage.ZH_TW -> "時間上限"
            AppLanguage.JA -> "時間上限"
            AppLanguage.DE -> "Zeitlimit"
            AppLanguage.ES -> "límite de tiempo"
            AppLanguage.FR -> "limite de temps"
            AppLanguage.ID -> "batas waktu"
            AppLanguage.IT -> "limite di tempo"
            AppLanguage.PL -> "limit czasu"
            AppLanguage.PT -> "limite de tempo"
            AppLanguage.KO -> "시간 제한"
        }
        "NETWORK" -> when (language) {
            AppLanguage.RU -> "сеть"
            AppLanguage.EN -> "network"
            AppLanguage.ZH_TW -> "網路中斷"
            AppLanguage.JA -> "ネットワーク"
            AppLanguage.DE -> "Netzwerk"
            AppLanguage.ES -> "red"
            AppLanguage.FR -> "réseau"
            AppLanguage.ID -> "jaringan"
            AppLanguage.IT -> "rete"
            AppLanguage.PL -> "sieć"
            AppLanguage.PT -> "rede"
            AppLanguage.KO -> "네트워크"
        }
        "STOPPED" -> when (language) {
            AppLanguage.RU -> "остановка системой"
            AppLanguage.EN -> "stopped by system"
            AppLanguage.ZH_TW -> "系統停止"
            AppLanguage.JA -> "システム停止"
            AppLanguage.DE -> "vom System gestoppt"
            AppLanguage.ES -> "detenido por el sistema"
            AppLanguage.FR -> "arrêté par le système"
            AppLanguage.ID -> "dihentikan sistem"
            AppLanguage.IT -> "fermato dal sistema"
            AppLanguage.PL -> "zatrzymano przez system"
            AppLanguage.PT -> "parado pelo sistema"
            AppLanguage.KO -> "시스템 중지"
        }
        else -> when (language) {
            AppLanguage.RU -> "завершено"
            AppLanguage.EN -> "completed"
            AppLanguage.ZH_TW -> "完成"
            AppLanguage.JA -> "完了"
            AppLanguage.DE -> "abgeschlossen"
            AppLanguage.ES -> "completado"
            AppLanguage.FR -> "terminé"
            AppLanguage.ID -> "selesai"
            AppLanguage.IT -> "completato"
            AppLanguage.PL -> "zakończono"
            AppLanguage.PT -> "concluído"
            AppLanguage.KO -> "완료"
        }
    }

    fun lyricsRunLogSummaryLine(
        mode: String,
        tracksChecked: Int,
        requestsCount: Int,
        durationSec: Int,
        stopReasonCode: String
    ): String {
        val reason = lyricsRunStopReasonLabel(stopReasonCode)
        return when (language) {
            AppLanguage.RU -> "Итог [$mode]: треков $tracksChecked, запросов $requestsCount, ${durationSec}с ($reason)"
            AppLanguage.EN -> "Run [$mode]: tracks $tracksChecked, requests $requestsCount, ${durationSec}s ($reason)"
            AppLanguage.ZH_TW -> "執行摘要 [$mode]：曲目 $tracksChecked，請求 $requestsCount，${durationSec}秒 ($reason)"
            AppLanguage.JA -> "実行結果 [$mode]: 曲数 $tracksChecked、リクエスト $requestsCount、${durationSec}秒 ($reason)"
            AppLanguage.DE -> "Lauf [$mode]: Titel $tracksChecked, Anfragen $requestsCount, ${durationSec}s ($reason)"
            AppLanguage.ES -> "Resumen [$mode]: pistas $tracksChecked, solicitudes $requestsCount, ${durationSec}s ($reason)"
            AppLanguage.FR -> "Bilan [$mode] : titres $tracksChecked, requêtes $requestsCount, ${durationSec}s ($reason)"
            AppLanguage.ID -> "Ringkasan [$mode]: lagu $tracksChecked, permintaan $requestsCount, ${durationSec}d ($reason)"
            AppLanguage.IT -> "Riepilogo [$mode]: brani $tracksChecked, richieste $requestsCount, ${durationSec}s ($reason)"
            AppLanguage.PL -> "Podsumowanie [$mode]: utwory $tracksChecked, żądania $requestsCount, ${durationSec}s ($reason)"
            AppLanguage.PT -> "Resumo [$mode]: faixas $tracksChecked, requisições $requestsCount, ${durationSec}s ($reason)"
            AppLanguage.KO -> "실행 요약 [$mode]: 곡 $tracksChecked, 요청 $requestsCount, ${durationSec}초 ($reason)"
        }
    }

    val playerCoverBrightnessLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Яркость фона плеера"
            AppLanguage.EN -> "Player background brightness"
            AppLanguage.ZH_TW -> "播放器背景亮度"
            AppLanguage.JA -> "プレーヤー背景の明るさ"
            AppLanguage.DE -> "Helligkeit des Player-Hintergrunds"
            AppLanguage.ES -> "Brillo del fondo del reproductor"
            AppLanguage.FR -> "Luminosité de l'arrière-plan du lecteur"
            AppLanguage.ID -> "Kecerahan latar pemutar"
            AppLanguage.IT -> "Luminosità sfondo lettore"
            AppLanguage.PL -> "Jasność tła odtwarzacza"
            AppLanguage.PT -> "Brilho do fundo do reprodutor"
            AppLanguage.KO -> "플레이어 배경 밝기"
        }

    val coverGlowIntensityLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Свечение вокруг обложки"
            AppLanguage.EN -> "Cover glow"
            AppLanguage.ZH_TW -> "封面周圍發光"
            AppLanguage.JA -> "カバー周辺の輝き"
            AppLanguage.DE -> "Leuchten um das Cover"
            AppLanguage.ES -> "Resplandor alrededor de la portada"
            AppLanguage.FR -> "Lueur autour de la pochette"
            AppLanguage.ID -> "Pendaran di sekitar sampul"
            AppLanguage.IT -> "Bagliore intorno alla copertina"
            AppLanguage.PL -> "Poświata wokół okładki"
            AppLanguage.PT -> "Brilho ao redor da capa"
            AppLanguage.KO -> "커버 주변 빛번짐"
        }

    val lanCacheMaxLimitLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Максимальный размер кэша"
            AppLanguage.EN -> "Maximum cache size"
            AppLanguage.ZH_TW -> "快取大小上限"
            AppLanguage.JA -> "最大キャッシュサイズ"
            AppLanguage.DE -> "Maximale Cache-Größe"
            AppLanguage.ES -> "Tamaño máximo de caché"
            AppLanguage.FR -> "Taille maximale du cache"
            AppLanguage.ID -> "Ukuran cache maksimum"
            AppLanguage.IT -> "Dimensione massima cache"
            AppLanguage.PL -> "Maksymalny rozmiar pamięci podręcznej"
            AppLanguage.PT -> "Tamanho máximo do cache"
            AppLanguage.KO -> "최대 캐시 크기"
        }

    val lanCacheMaximumOption: String
        get() = when (language) {
            AppLanguage.RU -> "Максимум"
            AppLanguage.EN -> "Maximum"
            AppLanguage.ZH_TW -> "最大"
            AppLanguage.JA -> "最大"
            AppLanguage.DE -> "Maximum"
            AppLanguage.ES -> "Máximo"
            AppLanguage.FR -> "Maximum"
            AppLanguage.ID -> "Maksimum"
            AppLanguage.IT -> "Massimo"
            AppLanguage.PL -> "Maksimum"
            AppLanguage.PT -> "Máximo"
            AppLanguage.KO -> "최대"
        }

    fun lanCacheUsedShort(usedFormatted: String): String = when (language) {
        AppLanguage.RU -> "Занято: $usedFormatted"
        AppLanguage.EN -> "Used: $usedFormatted"
        AppLanguage.ZH_TW -> "已用：$usedFormatted"
        AppLanguage.JA -> "使用中: $usedFormatted"
        AppLanguage.DE -> "Belegt: $usedFormatted"
        AppLanguage.ES -> "Usado: $usedFormatted"
        AppLanguage.FR -> "Utilisé : $usedFormatted"
        AppLanguage.ID -> "Terpakai: $usedFormatted"
        AppLanguage.IT -> "Usati: $usedFormatted"
        AppLanguage.PL -> "Zajęte: $usedFormatted"
        AppLanguage.PT -> "Usado: $usedFormatted"
        AppLanguage.KO -> "사용 중: $usedFormatted"
    }

    val lyricsDownloadChannelName: String
        get() = when (language) {
            AppLanguage.RU -> "Загрузка текстов"
            AppLanguage.EN -> "Lyrics Download"
            AppLanguage.ZH_TW -> "歌詞下載"
            AppLanguage.JA -> "歌詞のダウンロード"
            AppLanguage.DE -> "Songtext-Download"
            AppLanguage.ES -> "Descarga de letras"
            AppLanguage.FR -> "Téléchargement des paroles"
            AppLanguage.ID -> "Unduhan Lirik"
            AppLanguage.IT -> "Download testi"
            AppLanguage.PL -> "Pobieranie tekstów"
            AppLanguage.PT -> "Download de letras"
            AppLanguage.KO -> "가사 다운로드"
        }

    val lyricsDownloadChannelDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Уведомления о прогрессе фоновой загрузки текстов песен"
            AppLanguage.EN -> "Progress notifications for background lyrics downloads"
            AppLanguage.ZH_TW -> "背景下載歌詞的進度通知"
            AppLanguage.JA -> "バックグラウンドでの歌詞ダウンロード進捗通知"
            AppLanguage.DE -> "Fortschrittsbenachrichtigungen beim Hintergrund-Download von Songtexten"
            AppLanguage.ES -> "Notificaciones de progreso al descargar letras en segundo plano"
            AppLanguage.FR -> "Notifications de progression du téléchargement des paroles en arrière-plan"
            AppLanguage.ID -> "Notifikasi progres untuk unduhan lirik di latar belakang"
            AppLanguage.IT -> "Notifiche di avanzamento per il download dei testi in background"
            AppLanguage.PL -> "Powiadomienia o postępie pobierania tekstów w tle"
            AppLanguage.PT -> "Notificações de progresso do download de letras em segundo plano"
            AppLanguage.KO -> "백그라운드 가사 다운로드 진행 상태 알림"
        }

    fun lyricsDownloadProgressNotifText(current: Int, total: Int): String = when (language) {
        AppLanguage.RU -> "Загрузка текстов: $current из $total"
        AppLanguage.EN -> "Downloading lyrics: $current of $total"
        AppLanguage.ZH_TW -> "正在下載歌詞：$current / $total"
        AppLanguage.JA -> "歌詞をダウンロード中: $current / $total"
        AppLanguage.DE -> "Songtexte werden geladen: $current von $total"
        AppLanguage.ES -> "Descargando letras: $current de $total"
        AppLanguage.FR -> "Téléchargement des paroles : $current sur $total"
        AppLanguage.ID -> "Mengunduh lirik: $current dari $total"
        AppLanguage.IT -> "Download testi: $current di $total"
        AppLanguage.PL -> "Pobieranie tekstów: $current z $total"
        AppLanguage.PT -> "Baixando letras: $current de $total"
        AppLanguage.KO -> "가사 다운로드 중: $current / $total"
    }

    val lyricsDownloadCompleteNotifTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Загрузка текстов завершена"
            AppLanguage.EN -> "Lyrics download complete"
            AppLanguage.ZH_TW -> "歌詞下載完成"
            AppLanguage.JA -> "歌詞のダウンロード完了"
            AppLanguage.DE -> "Songtext-Download abgeschlossen"
            AppLanguage.ES -> "Descarga de letras completada"
            AppLanguage.FR -> "Téléchargement des paroles terminé"
            AppLanguage.ID -> "Unduhan lirik selesai"
            AppLanguage.IT -> "Download testi completato"
            AppLanguage.PL -> "Pobieranie tekstów zakończone"
            AppLanguage.PT -> "Download de letras concluído"
            AppLanguage.KO -> "가사 다운로드 완료"
        }

    fun lyricsDownloadCompleteNotifText(
        loadedCount: Int,
        notFoundCount: Int,
        failedCount: Int = 0
    ): String = lyricsDownloadCompleteSummary(
        loaded = loadedCount,
        notFound = notFoundCount,
        failed = failedCount
    )

    val notificationPermissionRationaleTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Уведомления о загрузке текстов"
            AppLanguage.EN -> "Lyrics Download Notifications"
            AppLanguage.ZH_TW -> "歌詞下載通知"
            AppLanguage.JA -> "歌詞ダウンロードの通知"
            AppLanguage.DE -> "Benachrichtigungen für Songtext-Downloads"
            AppLanguage.ES -> "Notificaciones de descarga de letras"
            AppLanguage.FR -> "Notifications de téléchargement des paroles"
            AppLanguage.ID -> "Notifikasi Unduhan Lirik"
            AppLanguage.IT -> "Notifiche download testi"
            AppLanguage.PL -> "Powiadomienia o pobieraniu tekstów"
            AppLanguage.PT -> "Notificações de download de letras"
            AppLanguage.KO -> "가사 다운로드 알림"
        }

    val notificationPermissionRationaleMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Разрешите отправку уведомлений, чтобы отслеживать прогресс фоновой загрузки текстов в шторке и при необходимости отменять её, даже когда приложение закрыто."
            AppLanguage.EN -> "Allow notifications to track background lyrics download progress in the notification shade and cancel it anytime, even when the app is closed."
            AppLanguage.ZH_TW -> "允許通知以在通知欄查看背景歌詞下載進度，並在關閉應用程式時隨時取消。"
            AppLanguage.JA -> "アプリを閉じていても通知欄で歌詞のバックグラウンドダウンロード進捗を確認・キャンセルできるよう、通知を許可してください。"
            AppLanguage.DE -> "Erlauben Sie Benachrichtigungen, um den Hintergrund-Download von Songtexten in der Statusleiste zu verfolgen und jederzeit abzubrechen."
            AppLanguage.ES -> "Permite las notificaciones para ver el progreso de descarga de letras en segundo plano y cancelarla en cualquier momento."
            AppLanguage.FR -> "Autorisez les notifications pour suivre la progression du téléchargement des paroles en arrière-plan et l'annuler à tout moment."
            AppLanguage.ID -> "Izinkan notifikasi untuk memantau progres unduhan lirik di latar belakang dan membatalkannya kapan saja."
            AppLanguage.IT -> "Consenti le notifiche per seguire l'avanzamento del download dei testi in background e annullarlo in qualsiasi momento."
            AppLanguage.PL -> "Zezwól na powiadomienia, aby śledzić postęp pobierania tekstów w tle na pasku powiadomień i móc je anulować."
            AppLanguage.PT -> "Permita notificações para acompanhar o progresso do download de letras em segundo plano e cancelá-lo a qualquer momento."
            AppLanguage.KO -> "앱을 닫아도 알림창에서 백그라운드 가사 다운로드 진행 상황을 확인하고 취소할 수 있도록 알림 권한을 허용해 주세요."
        }

    val notificationPermissionAllowButton: String
        get() = when (language) {
            AppLanguage.RU -> "Разрешить"
            AppLanguage.EN -> "Allow"
            AppLanguage.ZH_TW -> "允許"
            AppLanguage.JA -> "許可する"
            AppLanguage.DE -> "Erlauben"
            AppLanguage.ES -> "Permitir"
            AppLanguage.FR -> "Autoriser"
            AppLanguage.ID -> "Izinkan"
            AppLanguage.IT -> "Consenti"
            AppLanguage.PL -> "Zezwól"
            AppLanguage.PT -> "Permitir"
            AppLanguage.KO -> "허용"
        }

    val notificationPermissionSkipButton: String
        get() = when (language) {
            AppLanguage.RU -> "Без уведомлений"
            AppLanguage.EN -> "Without notifications"
            AppLanguage.ZH_TW -> "不使用通知"
            AppLanguage.JA -> "通知なしで続行"
            AppLanguage.DE -> "Ohne Benachrichtigung"
            AppLanguage.ES -> "Sin notificaciones"
            AppLanguage.FR -> "Sans notification"
            AppLanguage.ID -> "Tanpa notifikasi"
            AppLanguage.IT -> "Senza notifiche"
            AppLanguage.PL -> "Bez powiadomień"
            AppLanguage.PT -> "Sem notificações"
            AppLanguage.KO -> "알림 없이 계속"
        }

    val queueItemRemovedMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Удалено"
            AppLanguage.EN -> "Removed"
            AppLanguage.ZH_TW -> "已移除"
            AppLanguage.JA -> "削除しました"
            AppLanguage.DE -> "Entfernt"
            AppLanguage.ES -> "Eliminado"
            AppLanguage.FR -> "Supprimé"
            AppLanguage.ID -> "Dihapus"
            AppLanguage.IT -> "Rimosso"
            AppLanguage.PL -> "Usunięto"
            AppLanguage.PT -> "Removido"
            AppLanguage.KO -> "삭제됨"
        }

    val undoAction: String
        get() = when (language) {
            AppLanguage.RU -> "Отменить"
            AppLanguage.EN -> "Undo"
            AppLanguage.ZH_TW -> "復原"
            AppLanguage.JA -> "元に戻す"
            AppLanguage.DE -> "Rückgängig"
            AppLanguage.ES -> "Deshacer"
            AppLanguage.FR -> "Annuler"
            AppLanguage.ID -> "Urungkan"
            AppLanguage.IT -> "Annulla"
            AppLanguage.PL -> "Cofnij"
            AppLanguage.PT -> "Desfazer"
            AppLanguage.KO -> "실행 취소"
        }

    val queueDragHandleDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Удерживайте и перетащите для изменения порядка"
            AppLanguage.EN -> "Hold and drag to reorder"
            AppLanguage.ZH_TW -> "長按並拖曳以調整順序"
            AppLanguage.JA -> "長押ししてドラッグで並べ替え"
            AppLanguage.DE -> "Gedrückt halten und ziehen zum Sortieren"
            AppLanguage.ES -> "Mantén presionado y arrastra para reordenar"
            AppLanguage.FR -> "Maintenir et glisser pour réorganiser"
            AppLanguage.ID -> "Tahan dan seret untuk mengubah urutan"
            AppLanguage.IT -> "Tieni premuto e trascina per riordinare"
            AppLanguage.PL -> "Przytrzymaj i przeciągnij, aby zmienić kolejność"
            AppLanguage.PT -> "Segure e arraste para reordenar"
            AppLanguage.KO -> "길게 눌러 드래그하여 순서 변경"
        }

    val lanPermissionModeLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Права участников"
            AppLanguage.EN -> "Member permissions"
            AppLanguage.ZH_TW -> "成員權限"
            AppLanguage.JA -> "参加者の権限"
            AppLanguage.DE -> "Mitgliederrechte"
            AppLanguage.ES -> "Permisos de los participantes"
            AppLanguage.FR -> "Droits des participants"
            AppLanguage.ID -> "Izin peserta"
            AppLanguage.IT -> "Permessi partecipanti"
            AppLanguage.PL -> "Uprawnienia uczestników"
            AppLanguage.PT -> "Permissões dos participantes"
            AppLanguage.KO -> "참여자 권한"
        }

    val lanModeHostOnlyTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Создатель — админ"
            AppLanguage.EN -> "Creator is admin"
            AppLanguage.ZH_TW -> "建立者為管理員"
            AppLanguage.JA -> "作成者が管理者"
            AppLanguage.DE -> "Ersteller ist Admin"
            AppLanguage.ES -> "El creador es administrador"
            AppLanguage.FR -> "Le créateur est admin"
            AppLanguage.ID -> "Pembuat adalah admin"
            AppLanguage.IT -> "Il creatore è admin"
            AppLanguage.PL -> "Twórca jest administratorem"
            AppLanguage.PT -> "Criador é administrador"
            AppLanguage.KO -> "방장이 관리자"
        }

    val lanModeHostOnlyDesc: String
        get() = when (language) {
            AppLanguage.RU -> "У создателя полный контроль. Остальные могут только добавлять треки в конец очереди."
            AppLanguage.EN -> "Creator has full control. Others can only add tracks to the end of the queue."
            AppLanguage.ZH_TW -> "建立者擁有完整控制權，其他成員只能將曲目加入佇列末尾。"
            AppLanguage.JA -> "作成者がすべての操作を行えます。他の参加者は末尾への曲追加のみ可能です。"
            AppLanguage.DE -> "Volle Kontrolle für den Ersteller. Andere können Titel nur ans Ende der Warteschlange anfügen."
            AppLanguage.ES -> "Control total para el creador. Los demás solo pueden añadir pistas al final de la cola."
            AppLanguage.FR -> "Contrôle total pour le créateur. Les autres peuvent uniquement ajouter des titres à la fin."
            AppLanguage.ID -> "Kontrol penuh bagi pembuat. Peserta lain hanya dapat menambahkan lagu ke akhir antrean."
            AppLanguage.IT -> "Controllo completo al creatore. Gli altri possono solo aggiungere brani in fondo alla coda."
            AppLanguage.PL -> "Twórca ma pełną kontrolę. Pozostali mogą tylko dodawać utwory na koniec kolejki."
            AppLanguage.PT -> "Controle total para o criador. Os outros só podem adicionar faixas ao final da fila."
            AppLanguage.KO -> "방장이 모든 제어 권한을 가지며, 다른 참여자는 대기열 끝에 곡만 추가할 수 있습니다."
        }

    val lanModeEveryoneTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Все — админы"
            AppLanguage.EN -> "Everyone is admin"
            AppLanguage.ZH_TW -> "所有人皆為管理員"
            AppLanguage.JA -> "全員が管理者"
            AppLanguage.DE -> "Alle sind Admins"
            AppLanguage.ES -> "Todos son administradores"
            AppLanguage.FR -> "Tout le monde est admin"
            AppLanguage.ID -> "Semua adalah admin"
            AppLanguage.IT -> "Tutti sono admin"
            AppLanguage.PL -> "Wszyscy są administratorami"
            AppLanguage.PT -> "Todos são administradores"
            AppLanguage.KO -> "모두가 관리자"
        }

    val lanModeEveryoneDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Все участники имеют одинаковые права на очередь и управление воспроизведением."
            AppLanguage.EN -> "All participants share full control over the queue and playback."
            AppLanguage.ZH_TW -> "所有參與者對佇列與播放擁有相同的控制權。"
            AppLanguage.JA -> "参加者全員が再生とキューのすべての操作を行えます。"
            AppLanguage.DE -> "Alle Teilnehmer haben gleiche Rechte für Warteschlange und Wiedergabe."
            AppLanguage.ES -> "Todos los participantes tienen los mismos permisos sobre la cola y la reproducción."
            AppLanguage.FR -> "Tous les participants ont les mêmes droits sur la file d'attente et la lecture."
            AppLanguage.ID -> "Semua peserta memiliki hak yang sama atas antrean dan pemutaran."
            AppLanguage.IT -> "Tutti i partecipanti hanno gli stessi permessi su coda e riproduzione."
            AppLanguage.PL -> "Wszyscy uczestnicy mają równe prawa do zarządzania kolejką i odtwarzaniem."
            AppLanguage.PT -> "Todos os participantes têm os mesmos direitos sobre a fila e a reprodução."
            AppLanguage.KO -> "모든 참여자가 대기열과 재생 제어에 대해 동일한 권한을 가집니다."
        }

    val lanAdminBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Админ"
            AppLanguage.EN -> "Admin"
            AppLanguage.ZH_TW -> "管理員"
            AppLanguage.JA -> "管理者"
            AppLanguage.DE -> "Admin"
            AppLanguage.ES -> "Admin"
            AppLanguage.FR -> "Admin"
            AppLanguage.ID -> "Admin"
            AppLanguage.IT -> "Admin"
            AppLanguage.PL -> "Admin"
            AppLanguage.PT -> "Admin"
            AppLanguage.KO -> "관리자"
        }

    val lanAddLocalQueueDialogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Добавить текущую очередь в комнату?"
            AppLanguage.EN -> "Add current queue to the room?"
            AppLanguage.ZH_TW -> "要將目前的佇列加入房間嗎？"
            AppLanguage.JA -> "現在のキューをルームに追加しますか？"
            AppLanguage.DE -> "Aktuelle Warteschlange in den Raum übernehmen?"
            AppLanguage.ES -> "¿Añadir la cola actual a la sala?"
            AppLanguage.FR -> "Ajouter la file actuelle au salon ?"
            AppLanguage.ID -> "Tambahkan antrean saat ini ke ruangan?"
            AppLanguage.IT -> "Aggiungere la coda attuale alla stanza?"
            AppLanguage.PL -> "Dodać bieżącą kolejkę do pokoju?"
            AppLanguage.PT -> "Adicionar a fila atual à sala?"
            AppLanguage.KO -> "현재 대기열을 방에 추가할까요?"
        }

    fun lanAddLocalQueueDialogMessage(count: Int): String {
        val formattedCount = formatTracksCount(count)
        return when (language) {
            AppLanguage.RU -> "В вашей локальной очереди сейчас $formattedCount. Перенести их в общую очередь комнаты?"
            AppLanguage.EN -> "Your local queue has $formattedCount. Include them in the shared room queue?"
            AppLanguage.ZH_TW -> "您的本機佇列中有 $formattedCount。是否將其加入房間共享佇列？"
            AppLanguage.JA -> "ローカルの再生キューに $formattedCount あります。ルームの共有キューに追加しますか？"
            AppLanguage.DE -> "Ihre lokale Warteschlange enthält $formattedCount. In den gemeinsamen Raum übernehmen?"
            AppLanguage.ES -> "Tu cola local tiene $formattedCount. ¿Quieres incluirlas en la cola de la sala?"
            AppLanguage.FR -> "Votre file locale contient $formattedCount. Les inclure dans la file du salon ?"
            AppLanguage.ID -> "Antrean lokal Anda memiliki $formattedCount. Masukkan ke antrean ruangan bersama?"
            AppLanguage.IT -> "La tua coda locale contiene $formattedCount. Includerli nella coda della stanza?"
            AppLanguage.PL -> "Twoja lokalna kolejka zawiera $formattedCount. Przenieść je do wspólnej kolejki pokoju?"
            AppLanguage.PT -> "Sua fila local tem $formattedCount. Deseja incluí-las na fila compartilhada da sala?"
            AppLanguage.KO -> "로컬 대기열에 ${formattedCount}이(가) 있습니다. 방의 공유 대기열로 가져올까요?"
        }
    }

    val lanAddLocalQueueYes: String
        get() = when (language) {
            AppLanguage.RU -> "Да, перенести"
            AppLanguage.EN -> "Yes, include"
            AppLanguage.ZH_TW -> "是，加入"
            AppLanguage.JA -> "はい、追加する"
            AppLanguage.DE -> "Ja, übernehmen"
            AppLanguage.ES -> "Sí, añadir"
            AppLanguage.FR -> "Oui, inclure"
            AppLanguage.ID -> "Ya, sertakan"
            AppLanguage.IT -> "Sì, includi"
            AppLanguage.PL -> "Tak, przenieś"
            AppLanguage.PT -> "Sim, incluir"
            AppLanguage.KO -> "예, 가져오기"
        }

    val lanAddLocalQueueNo: String
        get() = when (language) {
            AppLanguage.RU -> "Нет, пустая очередь"
            AppLanguage.EN -> "No, start empty"
            AppLanguage.ZH_TW -> "否，清空開始"
            AppLanguage.JA -> "いいえ、空で開始"
            AppLanguage.DE -> "Nein, leer starten"
            AppLanguage.ES -> "No, empezar vacía"
            AppLanguage.FR -> "Non, démarrer vide"
            AppLanguage.ID -> "Tidak, mulai kosong"
            AppLanguage.IT -> "No, inizia vuota"
            AppLanguage.PL -> "Nie, pusta kolejka"
            AppLanguage.PT -> "Não, iniciar vazia"
            AppLanguage.KO -> "아니오, 비워 두기"
        }

    val lanReplaceQueueWarningTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Замена очереди при входе"
            AppLanguage.EN -> "Replace local queue?"
            AppLanguage.ZH_TW -> "將替換本機佇列"
            AppLanguage.JA -> "キューの置き換え確認"
            AppLanguage.DE -> "Warteschlange ersetzen?"
            AppLanguage.ES -> "¿Reemplazar tu cola?"
            AppLanguage.FR -> "Remplacer votre file ?"
            AppLanguage.ID -> "Ganti antrean lokal?"
            AppLanguage.IT -> "Sostituire la coda?"
            AppLanguage.PL -> "Zastąpić Twoją kolejkę?"
            AppLanguage.PT -> "Substituir sua fila?"
            AppLanguage.KO -> "대기열 교체 안내"
        }

    val lanReplaceQueueWarningMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Ваша очередь будет заменена очередью комнаты. При выходе из комнаты прежняя локальная очередь восстановится на паузе."
            AppLanguage.EN -> "Your queue will be replaced by the room queue. When you leave the room, your previous local queue will be restored on pause."
            AppLanguage.ZH_TW -> "您的佇列將被房間佇列取代。離開房間時，原本的本機佇列將以暫停狀態恢復。"
            AppLanguage.JA -> "現在のキューはルームのキューに置き換えられます。ルーム退出時に元のキューが一時停止状態で復元されます。"
            AppLanguage.DE -> "Ihre Warteschlange wird durch die Raum-Warteschlange ersetzt. Beim Verlassen wird Ihre bisherige Warteschlange pausiert wiederhergestellt."
            AppLanguage.ES -> "Tu cola será reemplazada por la cola de la sala. Al salir de la sala, tu cola local se restaurará en pausa."
            AppLanguage.FR -> "Votre file sera remplacée par celle du salon. En quittant le salon, votre file locale sera restaurée en pause."
            AppLanguage.ID -> "Antrean Anda akan digantikan oleh antrean ruangan. Saat keluar, antrean lokal Anda akan dipulihkan dalam keadaan dijeda."
            AppLanguage.IT -> "La tua coda verrà sostituita dalla coda della stanza. Uscendo, la tua coda locale verrà ripristinata in pausa."
            AppLanguage.PL -> "Twoja kolejka zostanie zastąpiona kolejką pokoju. Po wyjściu z pokoju poprzednia kolejka zostanie przywrócona w stanie wstrzymania."
            AppLanguage.PT -> "Sua fila será substituída pela fila da sala. Ao sair, sua fila local anterior será restaurada em pausa."
            AppLanguage.KO -> "현재 대기열이 방의 대기열로 대체됩니다. 방에서 나가면 기존 로컬 대기열이 일시정지 상태로 복원됩니다."
        }

    val lanReplaceQueueConfirm: String
        get() = when (language) {
            AppLanguage.RU -> "Войти в комнату"
            AppLanguage.EN -> "Join room"
            AppLanguage.ZH_TW -> "加入房間"
            AppLanguage.JA -> "ルームに参加"
            AppLanguage.DE -> "Raum betreten"
            AppLanguage.ES -> "Entrar a la sala"
            AppLanguage.FR -> "Rejoindre le salon"
            AppLanguage.ID -> "Masuk ke ruangan"
            AppLanguage.IT -> "Entra nella stanza"
            AppLanguage.PL -> "Dołącz do pokoju"
            AppLanguage.PT -> "Entrar na sala"
            AppLanguage.KO -> "방 참가하기"
        }

    val lanInterceptPlayDialogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Добавить в очередь комнаты?"
            AppLanguage.EN -> "Add to room queue?"
            AppLanguage.ZH_TW -> "加入房間佇列？"
            AppLanguage.JA -> "ルームのキューに追加しますか？"
            AppLanguage.DE -> "Zur Raum-Warteschlange hinzufügen?"
            AppLanguage.ES -> "¿Añadir a la cola de la sala?"
            AppLanguage.FR -> "Ajouter à la file du salon ?"
            AppLanguage.ID -> "Tambahkan ke antrean ruangan?"
            AppLanguage.IT -> "Aggiungere alla coda della stanza?"
            AppLanguage.PL -> "Dodać do kolejki pokoju?"
            AppLanguage.PT -> "Adicionar à fila da sala?"
            AppLanguage.KO -> "방 대기열에 추가할까요?"
        }

    fun lanInterceptPlayDialogSubtitle(title: String, count: Int): String {
        return if (count <= 1) {
            title
        } else {
            "$title • ${formatTracksCount(count)}"
        }
    }

    val lanActionAddEnd: String
        get() = when (language) {
            AppLanguage.RU -> "В конец очереди"
            AppLanguage.EN -> "Add to end of queue"
            AppLanguage.ZH_TW -> "加入佇列末尾"
            AppLanguage.JA -> "キューの末尾に追加"
            AppLanguage.DE -> "Ans Ende der Warteschlange"
            AppLanguage.ES -> "Al final de la cola"
            AppLanguage.FR -> "À la fin de la file"
            AppLanguage.ID -> "Ke akhir antrean"
            AppLanguage.IT -> "In fondo alla coda"
            AppLanguage.PL -> "Na koniec kolejki"
            AppLanguage.PT -> "No final da fila"
            AppLanguage.KO -> "대기열 끝에 추가"
        }

    val lanActionPlayNext: String
        get() = when (language) {
            AppLanguage.RU -> "Следующим"
            AppLanguage.EN -> "Play next"
            AppLanguage.ZH_TW -> "下一首播放"
            AppLanguage.JA -> "次に再生"
            AppLanguage.DE -> "Als Nächstes abspielen"
            AppLanguage.ES -> "Reproducir siguiente"
            AppLanguage.FR -> "Lire ensuite"
            AppLanguage.ID -> "Putar berikutnya"
            AppLanguage.IT -> "Riproduci successivo"
            AppLanguage.PL -> "Odtwórz jako następny"
            AppLanguage.PT -> "Tocar a seguir"
            AppLanguage.KO -> "다음에 재생"
        }

    val lanActionPlayNow: String
        get() = when (language) {
            AppLanguage.RU -> "Играть сейчас"
            AppLanguage.EN -> "Play now"
            AppLanguage.ZH_TW -> "立即播放"
            AppLanguage.JA -> "今すぐ再生"
            AppLanguage.DE -> "Jetzt abspielen"
            AppLanguage.ES -> "Reproducir ahora"
            AppLanguage.FR -> "Lire maintenant"
            AppLanguage.ID -> "Putar sekarang"
            AppLanguage.IT -> "Riproduci ora"
            AppLanguage.PL -> "Odtwórz teraz"
            AppLanguage.PT -> "Tocar agora"
            AppLanguage.KO -> "지금 재생"
        }

    fun notifLanPeerJoined(peerName: String, membersCount: Int): String {
        val peersText = formatPeersCount(membersCount)
        return when (language) {
            AppLanguage.RU -> "$peerName присоединился ($peersText)"
            AppLanguage.EN -> "$peerName joined ($peersText)"
            AppLanguage.ZH_TW -> "$peerName 已加入（$peersText）"
            AppLanguage.JA -> "$peerName が参加しました（$peersText）"
            AppLanguage.DE -> "$peerName ist beigetreten ($peersText)"
            AppLanguage.ES -> "$peerName se unió ($peersText)"
            AppLanguage.FR -> "$peerName a rejoint ($peersText)"
            AppLanguage.ID -> "$peerName bergabung ($peersText)"
            AppLanguage.IT -> "$peerName si è unito ($peersText)"
            AppLanguage.PL -> "$peerName dołączył ($peersText)"
            AppLanguage.PT -> "$peerName entrou ($peersText)"
            AppLanguage.KO -> "$peerName 참가함 ($peersText)"
        }
    }

    fun notifLanPeerLeft(peerName: String, membersCount: Int): String {
        val peersText = formatPeersCount(membersCount)
        return when (language) {
            AppLanguage.RU -> "$peerName вышел ($peersText)"
            AppLanguage.EN -> "$peerName left ($peersText)"
            AppLanguage.ZH_TW -> "$peerName 已離開（$peersText）"
            AppLanguage.JA -> "$peerName が退出しました（$peersText）"
            AppLanguage.DE -> "$peerName hat den Raum verlassen ($peersText)"
            AppLanguage.ES -> "$peerName salió ($peersText)"
            AppLanguage.FR -> "$peerName a quitté ($peersText)"
            AppLanguage.ID -> "$peerName keluar ($peersText)"
            AppLanguage.IT -> "$peerName è uscito ($peersText)"
            AppLanguage.PL -> "$peerName opuścił pokój ($peersText)"
            AppLanguage.PT -> "$peerName saiu ($peersText)"
            AppLanguage.KO -> "$peerName 나감 ($peersText)"
        }
    }

    fun notifLanPeerAddedTrack(peerName: String, count: Int = 1): String {
        val tracksText = formatTracksCount(count)
        return when (language) {
            AppLanguage.RU -> "$peerName добавил $tracksText"
            AppLanguage.EN -> "$peerName added $tracksText"
            AppLanguage.ZH_TW -> "$peerName 加入了 $tracksText"
            AppLanguage.JA -> "$peerName が $tracksText を追加"
            AppLanguage.DE -> "$peerName hat $tracksText hinzugefügt"
            AppLanguage.ES -> "$peerName añadió $tracksText"
            AppLanguage.FR -> "$peerName a ajouté $tracksText"
            AppLanguage.ID -> "$peerName menambahkan $tracksText"
            AppLanguage.IT -> "$peerName ha aggiunto $tracksText"
            AppLanguage.PL -> "$peerName dodał $tracksText"
            AppLanguage.PT -> "$peerName adicionou $tracksText"
            AppLanguage.KO -> "$peerName 님이 $tracksText 추가함"
        }
    }

    val notifLanRoomClosedByHost: String
        get() = when (language) {
            AppLanguage.RU -> "Хост закрыл комнату. Локальная очередь восстановлена"
            AppLanguage.EN -> "Host closed the room. Local queue restored"
            AppLanguage.ZH_TW -> "房主已關閉房間，已恢復本機佇列"
            AppLanguage.JA -> "ホストがルームを終了しました。ローカルキューを復元しました"
            AppLanguage.DE -> "Host hat den Raum geschlossen. Lokale Warteschlange wiederhergestellt"
            AppLanguage.ES -> "El anfitrión cerró la sala. Cola local restaurada"
            AppLanguage.FR -> "L'hôte a fermé le salon. File locale restaurée"
            AppLanguage.ID -> "Host menutup ruangan. Antrean lokal dipulihkan"
            AppLanguage.IT -> "L'host ha chiuso la stanza. Coda locale ripristinata"
            AppLanguage.PL -> "Host zamknął pokój. Przywrócono lokalną kolejkę"
            AppLanguage.PT -> "O anfitrião fechou a sala. Fila local restaurada"
            AppLanguage.KO -> "방장이 방을 닫았습니다. 로컬 대기열이 복원되었습니다"
        }

    fun notifLanHostMigrated(newHostName: String): String = when (language) {
        AppLanguage.RU -> "Права хоста переданы: $newHostName"
        AppLanguage.EN -> "Host role transferred to $newHostName"
        AppLanguage.ZH_TW -> "房主權限已移交給 $newHostName"
        AppLanguage.JA -> "ホスト権限が $newHostName に移行されました"
        AppLanguage.DE -> "Host-Rolle übertragen an $newHostName"
        AppLanguage.ES -> "Rol de anfitrión transferido a $newHostName"
        AppLanguage.FR -> "Rôle d'hôte transféré à $newHostName"
        AppLanguage.ID -> "Peran host dialihkan ke $newHostName"
        AppLanguage.IT -> "Ruolo host trasferito a $newHostName"
        AppLanguage.PL -> "Uprawnienia hosta przekazane: $newHostName"
        AppLanguage.PT -> "Controle de anfitrião transferido para $newHostName"
        AppLanguage.KO -> "방장 권한이 ${newHostName}(으)로 이전됨"
    }

    val lanAutoApproveSendTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Разрешать автоматическую отправку ваших песен"
            AppLanguage.EN -> "Allow automatic sending of your songs"
            AppLanguage.ZH_TW -> "允許自動傳送您的歌曲"
            AppLanguage.JA -> "自分の曲の自動送信を許可"
            AppLanguage.DE -> "Automatisches Senden Ihrer Songs erlauben"
            AppLanguage.ES -> "Permitir el envío automático de tus canciones"
            AppLanguage.FR -> "Autoriser l'envoi automatique de vos morceaux"
            AppLanguage.ID -> "Izinkan pengiriman otomatis lagu Anda"
            AppLanguage.IT -> "Consenti l'invio automatico dei tuoi brani"
            AppLanguage.PL -> "Zezwalaj na automatyczne wysyłanie Twoich utworów"
            AppLanguage.PT -> "Permitir o envio automático das suas músicas"
            AppLanguage.KO -> "내 노래 자동 전송 허용"
        }

    val lanAutoApproveSendSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Отправлять аудиофайлы участникам комнаты без запроса подтверждения"
            AppLanguage.EN -> "Send audio files to room members without asking for confirmation"
            AppLanguage.ZH_TW -> "無須確認即可傳送音訊檔案給房間成員"
            AppLanguage.JA -> "確認なしでルームの参加者に音声ファイルを送信します"
            AppLanguage.DE -> "Audiodateien ohne Rückfrage an Raumteilnehmer senden"
            AppLanguage.ES -> "Enviar archivos de audio a los miembros de la sala sin pedir confirmación"
            AppLanguage.FR -> "Envoyer les fichiers audio aux membres du salon sans demander confirmation"
            AppLanguage.ID -> "Kirim file audio ke anggota ruang tanpa meminta konfirmasi"
            AppLanguage.IT -> "Invia i file audio ai partecipanti della stanza senza chiedere conferma"
            AppLanguage.PL -> "Wysyłaj pliki audio uczestnikom pokoju bez pytania o potwierdzenie"
            AppLanguage.PT -> "Enviar arquivos de áudio aos participantes da sala sem pedir confirmação"
            AppLanguage.KO -> "확인 요청 없이 방 참여자에게 오디오 파일 전송"
        }

    val lanDownloadFolderTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Папка для скачанных LAN-песен"
            AppLanguage.EN -> "Folder for saved LAN songs"
            AppLanguage.ZH_TW -> "已儲存 LAN 歌曲的資料夾"
            AppLanguage.JA -> "保存するLAN楽曲のフォルダ"
            AppLanguage.DE -> "Ordner für gespeicherte LAN-Songs"
            AppLanguage.ES -> "Carpeta para canciones LAN guardadas"
            AppLanguage.FR -> "Dossier pour les morceaux LAN enregistrés"
            AppLanguage.ID -> "Folder untuk lagu LAN tersimpan"
            AppLanguage.IT -> "Cartella per i brani LAN salvati"
            AppLanguage.PL -> "Folder na pobrane utwory LAN"
            AppLanguage.PT -> "Pasta para músicas LAN salvas"
            AppLanguage.KO -> "저장된 LAN 노래 폴더"
        }

    val lanDownloadFolderNotSelected: String
        get() = when (language) {
            AppLanguage.RU -> "Не выбрана (будет запрошена при скачивании)"
            AppLanguage.EN -> "Not selected (will be requested on first download)"
            AppLanguage.ZH_TW -> "尚未選擇（首次下載時詢問）"
            AppLanguage.JA -> "未選択（初回ダウンロード時に選択）"
            AppLanguage.DE -> "Nicht ausgewählt (wird beim ersten Download gefragt)"
            AppLanguage.ES -> "No seleccionada (se pedirá en la primera descarga)"
            AppLanguage.FR -> "Non sélectionné (demandé lors du premier téléchargement)"
            AppLanguage.ID -> "Belum dipilih (akan diminta saat unduhan pertama)"
            AppLanguage.IT -> "Non selezionata (verrà richiesta al primo download)"
            AppLanguage.PL -> "Nie wybrano (zostanie wskazany przy pierwszym pobraniu)"
            AppLanguage.PT -> "Não selecionada (será solicitada no primeiro download)"
            AppLanguage.KO -> "선택되지 않음 (첫 다운로드 시 선택 요청)"
        }

    val lanDownloadFolderChooseAction: String
        get() = when (language) {
            AppLanguage.RU -> "Выбрать"
            AppLanguage.EN -> "Choose"
            AppLanguage.ZH_TW -> "選擇"
            AppLanguage.JA -> "選択"
            AppLanguage.DE -> "Wählen"
            AppLanguage.ES -> "Elegir"
            AppLanguage.FR -> "Choisir"
            AppLanguage.ID -> "Pilih"
            AppLanguage.IT -> "Scegli"
            AppLanguage.PL -> "Wybierz"
            AppLanguage.PT -> "Escolher"
            AppLanguage.KO -> "선택"
        }

    val lanRequestDownloadTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Скачать трек у владельца?"
            AppLanguage.EN -> "Download track from owner?"
            AppLanguage.ZH_TW -> "向擁有者要求下載曲目？"
            AppLanguage.JA -> "オーナーから曲をダウンロードしますか？"
            AppLanguage.DE -> "Titel vom Eigentümer herunterladen?"
            AppLanguage.ES -> "¿Descargar canción del propietario?"
            AppLanguage.FR -> "Télécharger le morceau du propriétaire ?"
            AppLanguage.ID -> "Unduh lagu dari pemilik?"
            AppLanguage.IT -> "Scaricare il brano dal proprietario?"
            AppLanguage.PL -> "Pobrać utwór od właściciela?"
            AppLanguage.PT -> "Baixar faixa do proprietário?"
            AppLanguage.KO -> "소유자에게 곡 다운로드를 요청할까요?"
        }

    fun lanRequestDownloadMessage(trackTitle: String, ownerName: String): String = when (language) {
        AppLanguage.RU -> "Запросить скачивание «$trackTitle» у участника $ownerName? В выбранную папку сохранится только аудиофайл."
        AppLanguage.EN -> "Request downloading \"$trackTitle\" from $ownerName? Only the audio file will be saved to your selected folder."
        AppLanguage.ZH_TW -> "要向 $ownerName 要求下載「$trackTitle」嗎？僅會將音訊檔案儲存至您選擇的資料夾。"
        AppLanguage.JA -> "$ownerName に「$trackTitle」のダウンロードをリクエストしますか？選択したフォルダには音声ファイルのみが保存されます。"
        AppLanguage.DE -> "Download von „$trackTitle“ bei $ownerName anfragen? Nur die Audiodatei wird im ausgewählten Ordner gespeichert."
        AppLanguage.ES -> "¿Solicitar la descarga de «$trackTitle» a $ownerName? Solo se guardará el archivo de audio en la carpeta elegida."
        AppLanguage.FR -> "Demander le téléchargement de « $trackTitle » à $ownerName ? Seul le fichier audio sera enregistré dans votre dossier."
        AppLanguage.ID -> "Minta unduh \"$trackTitle\" dari $ownerName? Hanya file audio yang akan disimpan ke folder pilihan Anda."
        AppLanguage.IT -> "Richiedere il download di «$trackTitle» da $ownerName? Verrà salvato solo il file audio nella cartella selezionata."
        AppLanguage.PL -> "Poprosić o pobranie „$trackTitle” od użytkownika $ownerName? W wybranym folderze zostanie zapisany tylko plik audio."
        AppLanguage.PT -> "Solicitar o download de \"$trackTitle\" de $ownerName? Apenas o arquivo de áudio será salvo na pasta escolhida."
        AppLanguage.KO -> "$ownerName 님에게 \"$trackTitle\" 다운로드를 요청할까요? 선택한 폴더에는 오디오 파일만 저장됩니다."
    }

    val lanRequestDownloadConfirmButton: String
        get() = when (language) {
            AppLanguage.RU -> "Запросить"
            AppLanguage.EN -> "Request"
            AppLanguage.ZH_TW -> "要求下載"
            AppLanguage.JA -> "リクエスト"
            AppLanguage.DE -> "Anfragen"
            AppLanguage.ES -> "Solicitar"
            AppLanguage.FR -> "Demander"
            AppLanguage.ID -> "Minta"
            AppLanguage.IT -> "Richiedi"
            AppLanguage.PL -> "Poproś"
            AppLanguage.PT -> "Solicitar"
            AppLanguage.KO -> "요청"
        }

    val lanIncomingDownloadTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Запрос на скачивание трека"
            AppLanguage.EN -> "Track download request"
            AppLanguage.ZH_TW -> "曲目下載要求"
            AppLanguage.JA -> "曲のダウンロードリクエスト"
            AppLanguage.DE -> "Download-Anfrage für Titel"
            AppLanguage.ES -> "Solicitud de descarga de canción"
            AppLanguage.FR -> "Demande de téléchargement de morceau"
            AppLanguage.ID -> "Permintaan unduh lagu"
            AppLanguage.IT -> "Richiesta di download brano"
            AppLanguage.PL -> "Prośba o pobranie utworu"
            AppLanguage.PT -> "Solicitação de download de faixa"
            AppLanguage.KO -> "곡 다운로드 요청"
        }

    fun lanIncomingDownloadMessage(requesterName: String, trackTitle: String): String = when (language) {
        AppLanguage.RU -> "$requesterName хочет скачать «$trackTitle». Разрешить отправку аудиофайла?"
        AppLanguage.EN -> "$requesterName wants to download \"$trackTitle\". Allow sending the audio file?"
        AppLanguage.ZH_TW -> "$requesterName 想要下載「$trackTitle」。允許傳送音訊檔案嗎？"
        AppLanguage.JA -> "$requesterName が「$trackTitle」をダウンロードしようとしています。音声ファイルの送信を許可しますか？"
        AppLanguage.DE -> "$requesterName möchte „$trackTitle“ herunterladen. Senden der Audiodatei erlauben?"
        AppLanguage.ES -> "$requesterName quiere descargar «$trackTitle». ¿Permitir el envío del archivo de audio?"
        AppLanguage.FR -> "$requesterName souhaite télécharger « $trackTitle ». Autoriser l'envoi du fichier audio ?"
        AppLanguage.ID -> "$requesterName ingin mengunduh \"$trackTitle\". Izinkan pengiriman file audio?"
        AppLanguage.IT -> "$requesterName vuole scaricare «$trackTitle». Consentire l'invio del file audio?"
        AppLanguage.PL -> "$requesterName chce pobrać „$trackTitle”. Zezwolić na wysłanie pliku audio?"
        AppLanguage.PT -> "$requesterName deseja baixar \"$trackTitle\". Permitir o envio do arquivo de áudio?"
        AppLanguage.KO -> "$requesterName 님이 \"$trackTitle\" 다운로드를 요청했습니다. 오디오 파일 전송을 허용할까요?"
    }

    val lanIncomingDownloadDenyButton: String
        get() = when (language) {
            AppLanguage.RU -> "Отклонить"
            AppLanguage.EN -> "Deny"
            AppLanguage.ZH_TW -> "拒絕"
            AppLanguage.JA -> "拒否"
            AppLanguage.DE -> "Ablehnen"
            AppLanguage.ES -> "Rechazar"
            AppLanguage.FR -> "Refuser"
            AppLanguage.ID -> "Tolak"
            AppLanguage.IT -> "Rifiuta"
            AppLanguage.PL -> "Odrzuć"
            AppLanguage.PT -> "Recusar"
            AppLanguage.KO -> "거부"
        }

    val lanDownloadRequestSentTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Запрос отправлен"
            AppLanguage.EN -> "Request sent"
            AppLanguage.ZH_TW -> "已傳送要求"
            AppLanguage.JA -> "リクエストを送信しました"
            AppLanguage.DE -> "Anfrage gesendet"
            AppLanguage.ES -> "Solicitud enviada"
            AppLanguage.FR -> "Demande envoyée"
            AppLanguage.ID -> "Permintaan terkirim"
            AppLanguage.IT -> "Richiesta inviata"
            AppLanguage.PL -> "Wysłano prośbę"
            AppLanguage.PT -> "Solicitação enviada"
            AppLanguage.KO -> "요청을 보냈습니다"
        }

    fun lanDownloadRequestSentSubtitle(ownerName: String): String = when (language) {
        AppLanguage.RU -> "Ожидаем подтверждения от $ownerName…"
        AppLanguage.EN -> "Waiting for $ownerName to confirm…"
        AppLanguage.ZH_TW -> "正在等待 $ownerName 確認…"
        AppLanguage.JA -> "$ownerName の承認を待っています…"
        AppLanguage.DE -> "Warte auf Bestätigung von $ownerName…"
        AppLanguage.ES -> "Esperando confirmación de $ownerName…"
        AppLanguage.FR -> "En attente de confirmation de $ownerName…"
        AppLanguage.ID -> "Menunggu konfirmasi dari $ownerName…"
        AppLanguage.IT -> "In attesa di conferma da $ownerName…"
        AppLanguage.PL -> "Oczekiwanie na potwierdzenie od $ownerName…"
        AppLanguage.PT -> "Aguardando confirmação de $ownerName…"
        AppLanguage.KO -> "$ownerName 님의 확인을 기다리는 중…"
    }

    val lanDownloadInProgressTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Скачивание трека…"
            AppLanguage.EN -> "Downloading track…"
            AppLanguage.ZH_TW -> "正在下載曲目…"
            AppLanguage.JA -> "曲をダウンロード中…"
            AppLanguage.DE -> "Titel wird heruntergeladen…"
            AppLanguage.ES -> "Descargando canción…"
            AppLanguage.FR -> "Téléchargement du morceau…"
            AppLanguage.ID -> "Mengunduh lagu…"
            AppLanguage.IT -> "Download brano in corso…"
            AppLanguage.PL -> "Pobieranie utworu…"
            AppLanguage.PT -> "Baixando faixa…"
            AppLanguage.KO -> "곡 다운로드 중…"
        }

    val lanDownloadSavedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Трек сохранён в библиотеку"
            AppLanguage.EN -> "Track saved to library"
            AppLanguage.ZH_TW -> "曲目已儲存至媒體庫"
            AppLanguage.JA -> "曲をライブラリに保存しました"
            AppLanguage.DE -> "Titel in Bibliothek gespeichert"
            AppLanguage.ES -> "Canción guardada en la biblioteca"
            AppLanguage.FR -> "Morceau enregistré dans la bibliothèque"
            AppLanguage.ID -> "Lagu disimpan ke pustaka"
            AppLanguage.IT -> "Brano salvato nella libreria"
            AppLanguage.PL -> "Utwór zapisany w bibliotece"
            AppLanguage.PT -> "Faixa salva na biblioteca"
            AppLanguage.KO -> "곡이 라이브러리에 저장되었습니다"
        }

    val lanDownloadDeniedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Владелец отклонил скачивание"
            AppLanguage.EN -> "Owner declined the download"
            AppLanguage.ZH_TW -> "擁有者已拒絕下載"
            AppLanguage.JA -> "オーナーがダウンロードを拒否しました"
            AppLanguage.DE -> "Eigentümer hat Download abgelehnt"
            AppLanguage.ES -> "El propietario rechazó la descarga"
            AppLanguage.FR -> "Le propriétaire a refusé le téléchargement"
            AppLanguage.ID -> "Pemilik menolak unduhan"
            AppLanguage.IT -> "Il proprietario ha rifiutato il download"
            AppLanguage.PL -> "Właściciel odrzucił pobieranie"
            AppLanguage.PT -> "O proprietário recusou o download"
            AppLanguage.KO -> "소유자가 다운로드를 거부했습니다"
        }

    val lanDownloadFailedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Не удалось скачать трек"
            AppLanguage.EN -> "Failed to download track"
            AppLanguage.ZH_TW -> "下載曲目失敗"
            AppLanguage.JA -> "曲のダウンロードに失敗しました"
            AppLanguage.DE -> "Titel-Download fehlgeschlagen"
            AppLanguage.ES -> "No se pudo descargar la canción"
            AppLanguage.FR -> "Échec du téléchargement du morceau"
            AppLanguage.ID -> "Gagal mengunduh lagu"
            AppLanguage.IT -> "Download del brano non riuscito"
            AppLanguage.PL -> "Nie udało się pobrać utworu"
            AppLanguage.PT -> "Falha ao baixar a faixa"
            AppLanguage.KO -> "곡 다운로드에 실패했습니다"
        }

    val lanDownloadFolderRequiredTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Папка не выбрана"
            AppLanguage.EN -> "No folder selected"
            AppLanguage.ZH_TW -> "未選擇資料夾"
            AppLanguage.JA -> "フォルダが未選択です"
            AppLanguage.DE -> "Kein Ordner ausgewählt"
            AppLanguage.ES -> "Carpeta no seleccionada"
            AppLanguage.FR -> "Aucun dossier sélectionné"
            AppLanguage.ID -> "Folder belum dipilih"
            AppLanguage.IT -> "Nessuna cartella selezionata"
            AppLanguage.PL -> "Nie wybrano folderu"
            AppLanguage.PT -> "Nenhuma pasta selecionada"
            AppLanguage.KO -> "폴더가 선택되지 않았습니다"
        }

    val lanDownloadActionDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Скачать трек у владельца"
            AppLanguage.EN -> "Download track from owner"
            AppLanguage.ZH_TW -> "向擁有者下載曲目"
            AppLanguage.JA -> "オーナーから曲をダウンロード"
            AppLanguage.DE -> "Titel vom Eigentümer herunterladen"
            AppLanguage.ES -> "Descargar canción del propietario"
            AppLanguage.FR -> "Télécharger le morceau du propriétaire"
            AppLanguage.ID -> "Unduh lagu dari pemilik"
            AppLanguage.IT -> "Scarica il brano dal proprietario"
            AppLanguage.PL -> "Pobierz utwór od właściciela"
            AppLanguage.PT -> "Baixar faixa do proprietário"
            AppLanguage.KO -> "소유자에게서 곡 다운로드"
        }

    val lanSettingsSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Кэш, автоотправка и папка для скачанных треков"
            AppLanguage.EN -> "Cache, auto-sending, and folder for saved songs"
            AppLanguage.ZH_TW -> "快取、自動傳送與已儲存歌曲資料夾"
            AppLanguage.JA -> "キャッシュ、自動送信、保存先フォルダの設定"
            AppLanguage.DE -> "Cache, automatisches Senden und Zielordner"
            AppLanguage.ES -> "Caché, envío automático y carpeta para canciones guardadas"
            AppLanguage.FR -> "Cache, envoi automatique et dossier pour les morceaux enregistrés"
            AppLanguage.ID -> "Cache, pengiriman otomatis, dan folder lagu tersimpan"
            AppLanguage.IT -> "Cache, invio automatico e cartella per i brani salvati"
            AppLanguage.PL -> "Pamięć podręczna, automatyczne wysyłanie i folder zapisu"
            AppLanguage.PT -> "Cache, envio automático e pasta para músicas salvas"
            AppLanguage.KO -> "캐시, 자동 전송 및 저장된 노래 폴더 설정"
        }

    val lanDownloadSavedAddedToFavoritesTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Трек скачан и добавлен в Избранное"
            AppLanguage.EN -> "Track saved & added to Favorites"
            AppLanguage.ZH_TW -> "曲目已下載並加入我的最愛"
            AppLanguage.JA -> "曲を保存し、お気に入りに追加しました"
            AppLanguage.DE -> "Titel gespeichert & zu Favoriten hinzugefügt"
            AppLanguage.ES -> "Canción guardada y añadida a Favoritos"
            AppLanguage.FR -> "Morceau enregistré et ajouté aux Favoris"
            AppLanguage.ID -> "Lagu disimpan & ditambahkan ke Favorit"
            AppLanguage.IT -> "Brano salvato e aggiunto ai Preferiti"
            AppLanguage.PL -> "Utwór zapisany i dodany do Ulubionych"
            AppLanguage.PT -> "Faixa salva e adicionada aos Favoritos"
            AppLanguage.KO -> "곡이 저장되어 즐겨찾기에 추가되었습니다"
        }

    fun lanDownloadSavedAddedToPlaylistTitle(playlistTitle: String): String = when (language) {
        AppLanguage.RU -> "Трек скачан и добавлен в «$playlistTitle»"
        AppLanguage.EN -> "Track saved & added to \"$playlistTitle\""
        AppLanguage.ZH_TW -> "曲目已下載並加入「$playlistTitle」"
        AppLanguage.JA -> "曲を保存し、「$playlistTitle」に追加しました"
        AppLanguage.DE -> "Titel gespeichert & zu „$playlistTitle“ hinzugefügt"
        AppLanguage.ES -> "Canción guardada y añadida a «$playlistTitle»"
        AppLanguage.FR -> "Morceau enregistré et ajouté à « $playlistTitle »"
        AppLanguage.ID -> "Lagu disimpan & ditambahkan ke \"$playlistTitle\""
        AppLanguage.IT -> "Brano salvato e aggiunto a «$playlistTitle»"
        AppLanguage.PL -> "Utwór zapisany i dodany do „$playlistTitle”"
        AppLanguage.PT -> "Faixa salva e adicionada a \"$playlistTitle\""
        AppLanguage.KO -> "곡이 저장되어 \"$playlistTitle\"에 추가되었습니다"
    }

    val lanSelectPlaylistToDownloadHint: String
        get() = when (language) {
            AppLanguage.RU -> "Трек будет скачан и добавлен в выбранный плейлист"
            AppLanguage.EN -> "Track will be downloaded and added to the selected playlist"
            AppLanguage.ZH_TW -> "曲目將會下載並加入所選播放清單"
            AppLanguage.JA -> "曲はダウンロードされて選択したプレイリストに追加されます"
            AppLanguage.DE -> "Titel wird heruntergeladen und zur gewählten Playlist hinzugefügt"
            AppLanguage.ES -> "La canción se descargará y añadirá a la lista seleccionada"
            AppLanguage.FR -> "Le morceau sera téléchargé et ajouté à la playlist choisie"
            AppLanguage.ID -> "Lagu akan diunduh dan ditambahkan ke playlist yang dipilih"
            AppLanguage.IT -> "Il brano verrà scaricato e aggiunto alla playlist selezionata"
            AppLanguage.PL -> "Utwór zostanie pobrany i dodany do wybranej playlisty"
            AppLanguage.PT -> "A faixa será baixada e adicionada à playlist selecionada"
            AppLanguage.KO -> "선택한 플레이리스트에 곡을 다운로드하여 추가합니다"
        }

    val addToLibraryOnlyAction: String
        get() = when (language) {
            AppLanguage.RU -> "Добавить в медиатеку"
            AppLanguage.EN -> "Add to library"
            AppLanguage.ZH_TW -> "加入音樂庫"
            AppLanguage.JA -> "ライブラリに追加"
            AppLanguage.DE -> "Zur Mediathek hinzufügen"
            AppLanguage.ES -> "Añadir a la biblioteca"
            AppLanguage.FR -> "Ajouter à la bibliothèque"
            AppLanguage.ID -> "Tambahkan ke pustaka"
            AppLanguage.IT -> "Aggiungi alla libreria"
            AppLanguage.PL -> "Dodaj do biblioteki"
            AppLanguage.PT -> "Adicionar à biblioteca"
            AppLanguage.KO -> "라이브러리에 추가"
        }

    val lanAddToLibrarySubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Скачать в папку без добавления в плейлист"
            AppLanguage.EN -> "Download to folder without adding to a playlist"
            AppLanguage.ZH_TW -> "下載至資料夾而不加入播放清單"
            AppLanguage.JA -> "プレイリストに追加せずフォルダに保存"
            AppLanguage.DE -> "In Ordner herunterladen, ohne zu einer Playlist hinzuzufügen"
            AppLanguage.ES -> "Descargar en la carpeta sin añadir a una lista"
            AppLanguage.FR -> "Télécharger dans le dossier sans ajouter à une playlist"
            AppLanguage.ID -> "Unduh ke folder tanpa menambahkan ke playlist"
            AppLanguage.IT -> "Scarica nella cartella senza aggiungere a una playlist"
            AppLanguage.PL -> "Pobierz do folderu bez dodawania do playlisty"
            AppLanguage.PT -> "Baixar na pasta sem adicionar a uma playlist"
            AppLanguage.KO -> "플레이리스트에 추가하지 않고 폴더에 다운로드"
        }

    val lanAlbumDownloadChoiceTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Скачать альбом или трек?"
            AppLanguage.EN -> "Download album or track?"
            AppLanguage.ZH_TW -> "下載整張專輯或單曲？"
            AppLanguage.JA -> "アルバム全体またはこの曲をダウンロードしますか？"
            AppLanguage.DE -> "Album oder Titel herunterladen?"
            AppLanguage.ES -> "¿Descargar álbum o pista?"
            AppLanguage.FR -> "Télécharger l'album ou le titre ?"
            AppLanguage.ID -> "Unduh album atau lagu?"
            AppLanguage.IT -> "Scaricare l'album o il brano?"
            AppLanguage.PL -> "Pobrać album czy utwór?"
            AppLanguage.PT -> "Baixar álbum ou faixa?"
            AppLanguage.KO -> "앨범 또는 곡을 다운로드할까요?"
        }

    fun lanAlbumDownloadChoiceMessage(trackTitle: String, albumTitle: String, trackCount: Int): String {
        val tracksText = formatTracksCount(trackCount)
        return when (language) {
            AppLanguage.RU -> "Трек «$trackTitle» входит в альбом «$albumTitle» ($tracksText). Что вы хотите скачать?"
            AppLanguage.EN -> "\"$trackTitle\" is part of the album \"$albumTitle\" ($tracksText). What would you like to download?"
            AppLanguage.ZH_TW -> "「$trackTitle」屬於專輯「$albumTitle」（$tracksText）。您想要下載什麼？"
            AppLanguage.JA -> "「$trackTitle」はアルバム「$albumTitle」（$tracksText）の収録曲です。どちらをダウンロードしますか？"
            AppLanguage.DE -> "„$trackTitle“ gehört zum Album „$albumTitle“ ($tracksText). Was möchten Sie herunterladen?"
            AppLanguage.ES -> "«$trackTitle» forma parte del álbum «$albumTitle» ($tracksText). ¿Qué deseas descargar?"
            AppLanguage.FR -> "« $trackTitle » fait partie de l'album « $albumTitle » ($tracksText). Que souhaitez-vous télécharger ?"
            AppLanguage.ID -> "\"$trackTitle\" termasuk dalam album \"$albumTitle\" ($tracksText). Apa yang ingin Anda unduh?"
            AppLanguage.IT -> "«$trackTitle» fa parte dell'album «$albumTitle» ($tracksText). Cosa vuoi scaricare?"
            AppLanguage.PL -> "Utwór „$trackTitle” pochodzi z albumu „$albumTitle” ($tracksText). Co chcesz pobrać?"
            AppLanguage.PT -> "\"$trackTitle\" faz parte do álbum \"$albumTitle\" ($tracksText). O que deseja baixar?"
            AppLanguage.KO -> "\"$trackTitle\" 곡은 앨범 \"$albumTitle\" ($tracksText)에 포함되어 있습니다. 어떻게 다운로드할까요?"
        }
    }

    fun lanDownloadEntireAlbumOption(trackCount: Int): String {
        val tracksText = formatTracksCount(trackCount)
        return when (language) {
            AppLanguage.RU -> "Скачать весь альбом ($tracksText)"
            AppLanguage.EN -> "Download entire album ($tracksText)"
            AppLanguage.ZH_TW -> "下載整張專輯（$tracksText）"
            AppLanguage.JA -> "アルバム全体をダウンロード（$tracksText）"
            AppLanguage.DE -> "Gesamtes Album herunterladen ($tracksText)"
            AppLanguage.ES -> "Descargar todo el álbum ($tracksText)"
            AppLanguage.FR -> "Télécharger tout l'album ($tracksText)"
            AppLanguage.ID -> "Unduh seluruh album ($tracksText)"
            AppLanguage.IT -> "Scarica tutto l'album ($tracksText)"
            AppLanguage.PL -> "Pobierz cały album ($tracksText)"
            AppLanguage.PT -> "Baixar o álbum inteiro ($tracksText)"
            AppLanguage.KO -> "앨범 전체 다운로드 ($tracksText)"
        }
    }

    val lanDownloadSingleTrackOnlyOption: String
        get() = when (language) {
            AppLanguage.RU -> "Только этот трек"
            AppLanguage.EN -> "Only this track"
            AppLanguage.ZH_TW -> "僅此曲目"
            AppLanguage.JA -> "この曲のみ"
            AppLanguage.DE -> "Nur diesen Titel"
            AppLanguage.ES -> "Solo esta pista"
            AppLanguage.FR -> "Seulement ce titre"
            AppLanguage.ID -> "Hanya lagu ini"
            AppLanguage.IT -> "Solo questo brano"
            AppLanguage.PL -> "Tylko ten utwór"
            AppLanguage.PT -> "Apenas esta faixa"
            AppLanguage.KO -> "이 곡만"
        }

    fun lanIncomingAlbumDownloadMessage(requesterName: String, albumTitle: String, trackCount: Int): String {
        val tracksText = formatTracksCount(trackCount)
        return when (language) {
            AppLanguage.RU -> "$requesterName хочет скачать альбом «$albumTitle» ($tracksText) с вашего устройства"
            AppLanguage.EN -> "$requesterName wants to download the album \"$albumTitle\" ($tracksText) from your device"
            AppLanguage.ZH_TW -> "$requesterName 想要從您的裝置下載專輯「$albumTitle」（$tracksText）"
            AppLanguage.JA -> "$requesterName さんがアルバム「$albumTitle」（$tracksText）のダウンロードをリクエストしています"
            AppLanguage.DE -> "$requesterName möchte das Album „$albumTitle“ ($tracksText) von deinem Gerät herunterladen"
            AppLanguage.ES -> "$requesterName quiere descargar el álbum «$albumTitle» ($tracksText) de tu dispositivo"
            AppLanguage.FR -> "$requesterName souhaite télécharger l'album « $albumTitle » ($tracksText) depuis votre appareil"
            AppLanguage.ID -> "$requesterName ingin mengunduh album \"$albumTitle\" ($tracksText) dari perangkat Anda"
            AppLanguage.IT -> "$requesterName vuole scaricare l'album «$albumTitle» ($tracksText) dal tuo dispositivo"
            AppLanguage.PL -> "$requesterName chce pobrać album „$albumTitle” ($tracksText) z Twojego urządzenia"
            AppLanguage.PT -> "$requesterName quer baixar o álbum \"$albumTitle\" ($tracksText) do seu dispositivo"
            AppLanguage.KO -> "$requesterName 님이 내 기기에서 앨범 \"$albumTitle\" ($tracksText) 다운로드를 요청했습니다"
        }
    }

    fun lanAlbumDownloadSavedTitle(albumTitle: String, savedCount: Int): String {
        val tracksText = formatTracksCount(savedCount)
        return when (language) {
            AppLanguage.RU -> "Альбом «$albumTitle» скачан ($tracksText)"
            AppLanguage.EN -> "Album \"$albumTitle\" saved ($tracksText)"
            AppLanguage.ZH_TW -> "已下載專輯「$albumTitle」（$tracksText）"
            AppLanguage.JA -> "アルバム「$albumTitle」を保存しました（$tracksText）"
            AppLanguage.DE -> "Album „$albumTitle“ gespeichert ($tracksText)"
            AppLanguage.ES -> "Álbum «$albumTitle» guardado ($tracksText)"
            AppLanguage.FR -> "Album « $albumTitle » enregistré ($tracksText)"
            AppLanguage.ID -> "Album \"$albumTitle\" disimpan ($tracksText)"
            AppLanguage.IT -> "Album «$albumTitle» salvato ($tracksText)"
            AppLanguage.PL -> "Zapisano album „$albumTitle” ($tracksText)"
            AppLanguage.PT -> "Álbum \"$albumTitle\" salvo ($tracksText)"
            AppLanguage.KO -> "앨범 \"$albumTitle\" 저장됨 ($tracksText)"
        }
    }

    val lanAlbumDownloadRequestSentTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Запрос на скачивание альбома отправлен"
            AppLanguage.EN -> "Album download request sent"
            AppLanguage.ZH_TW -> "已傳送專輯下載要求"
            AppLanguage.JA -> "アルバムのダウンロードリクエストを送信しました"
            AppLanguage.DE -> "Anfrage zum Album-Download gesendet"
            AppLanguage.ES -> "Solicitud de descarga de álbum enviada"
            AppLanguage.FR -> "Demande de téléchargement de l'album envoyée"
            AppLanguage.ID -> "Permintaan unduh album terkirim"
            AppLanguage.IT -> "Richiesta di download dell'album inviata"
            AppLanguage.PL -> "Wysłano prośbę o pobranie albumu"
            AppLanguage.PT -> "Solicitação de download do álbum enviada"
            AppLanguage.KO -> "앨범 다운로드 요청을 보냈습니다"
        }

    fun lanAlbumDownloadInProgressTitle(trackCount: Int): String {
        val tracksText = formatTracksCount(trackCount)
        return when (language) {
            AppLanguage.RU -> "Скачивание альбома ($tracksText)…"
            AppLanguage.EN -> "Downloading album ($tracksText)…"
            AppLanguage.ZH_TW -> "正在下載專輯（$tracksText）…"
            AppLanguage.JA -> "アルバムをダウンロード中（$tracksText）…"
            AppLanguage.DE -> "Album wird heruntergeladen ($tracksText)…"
            AppLanguage.ES -> "Descargando álbum ($tracksText)…"
            AppLanguage.FR -> "Téléchargement de l'album ($tracksText)…"
            AppLanguage.ID -> "Mengunduh album ($tracksText)…"
            AppLanguage.IT -> "Download dell'album in corso ($tracksText)…"
            AppLanguage.PL -> "Pobieranie albumu ($tracksText)…"
            AppLanguage.PT -> "Baixando álbum ($tracksText)…"
            AppLanguage.KO -> "앨범 다운로드 중 ($tracksText)…"
        }
    }

    val lanAlbumDownloadDeniedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Владелец отклонил скачивание альбома"
            AppLanguage.EN -> "Owner declined album download"
            AppLanguage.ZH_TW -> "擁有者已拒絕下載專輯"
            AppLanguage.JA -> "オーナーがアルバムのダウンロードを拒否しました"
            AppLanguage.DE -> "Eigentümer hat Album-Download abgelehnt"
            AppLanguage.ES -> "El propietario rechazó la descarga del álbum"
            AppLanguage.FR -> "Le propriétaire a refusé le téléchargement de l'album"
            AppLanguage.ID -> "Pemilik menolak unduhan album"
            AppLanguage.IT -> "Il proprietario ha rifiutato il download dell'album"
            AppLanguage.PL -> "Właściciel odrzucił pobieranie albumu"
            AppLanguage.PT -> "O proprietário recusou o download do álbum"
            AppLanguage.KO -> "소유자가 앨범 다운로드를 거부했습니다"
        }

    val lanAlbumDownloadFailedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Не удалось скачать альбом"
            AppLanguage.EN -> "Failed to download album"
            AppLanguage.ZH_TW -> "下載專輯失敗"
            AppLanguage.JA -> "アルバムのダウンロードに失敗しました"
            AppLanguage.DE -> "Album-Download fehlgeschlagen"
            AppLanguage.ES -> "No se pudo descargar el álbum"
            AppLanguage.FR -> "Échec du téléchargement de l'album"
            AppLanguage.ID -> "Gagal mengunduh album"
            AppLanguage.IT -> "Download dell'album non riuscito"
            AppLanguage.PL -> "Nie udało się pobrać albumu"
            AppLanguage.PT -> "Falha ao baixar o álbum"
            AppLanguage.KO -> "앨범 다운로드에 실패했습니다"
        }

    val lanAlbumDownloadSavedAddedToFavoritesTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Альбом скачан и добавлен в Избранное"
            AppLanguage.EN -> "Album saved & added to Favorites"
            AppLanguage.ZH_TW -> "專輯已下載並加入我的最愛"
            AppLanguage.JA -> "アルバムを保存し、お気に入りに追加しました"
            AppLanguage.DE -> "Album gespeichert & zu Favoriten hinzugefügt"
            AppLanguage.ES -> "Álbum guardado y añadido a Favoritos"
            AppLanguage.FR -> "Album enregistré et ajouté aux Favoris"
            AppLanguage.ID -> "Album disimpan & ditambahkan ke Favorit"
            AppLanguage.IT -> "Album salvato e aggiunto ai Preferiti"
            AppLanguage.PL -> "Album zapisany i dodany do Ulubionych"
            AppLanguage.PT -> "Álbum salvo e adicionado aos Favoritos"
            AppLanguage.KO -> "앨범이 저장되어 즐겨찾기에 추가되었습니다"
        }

    fun lanAlbumDownloadSavedAddedToPlaylistTitle(playlistTitle: String): String = when (language) {
        AppLanguage.RU -> "Альбом скачан и добавлен в «$playlistTitle»"
        AppLanguage.EN -> "Album saved & added to \"$playlistTitle\""
        AppLanguage.ZH_TW -> "專輯已下載並加入「$playlistTitle」"
        AppLanguage.JA -> "アルバムを保存し、「$playlistTitle」に追加しました"
        AppLanguage.DE -> "Album gespeichert & zu „$playlistTitle“ hinzugefügt"
        AppLanguage.ES -> "Álbum guardado y añadido a «$playlistTitle»"
        AppLanguage.FR -> "Album enregistré et ajouté à « $playlistTitle »"
        AppLanguage.ID -> "Album disimpan & ditambahkan ke \"$playlistTitle\""
        AppLanguage.IT -> "Album salvato e aggiunto a «$playlistTitle»"
        AppLanguage.PL -> "Album zapisany i dodany do „$playlistTitle”"
        AppLanguage.PT -> "Álbum salvo e adicionado a \"$playlistTitle\""
        AppLanguage.KO -> "앨범이 저장되어 \"$playlistTitle\"에 추가되었습니다"
    }

    val incorrectLyricsLink: String
        get() = when (language) {
            AppLanguage.RU -> "Некорректный текст"
            AppLanguage.EN -> "Incorrect lyrics"
            AppLanguage.ZH_TW -> "歌詞不正確"
            AppLanguage.JA -> "歌詞が正しくない"
            AppLanguage.DE -> "Falscher Songtext"
            AppLanguage.ES -> "Letra incorrecta"
            AppLanguage.FR -> "Paroles incorrectes"
            AppLanguage.ID -> "Lirik tidak tepat"
            AppLanguage.IT -> "Testo non corretto"
            AppLanguage.PL -> "Niepoprawny tekst"
            AppLanguage.PT -> "Letra incorreta"
            AppLanguage.KO -> "잘못된 가사"
        }

    val lyricsNotFoundEmptyTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Текст не найден"
            AppLanguage.EN -> "Lyrics not found"
            AppLanguage.ZH_TW -> "找不到歌詞"
            AppLanguage.JA -> "歌詞が見つかりません"
            AppLanguage.DE -> "Songtext nicht gefunden"
            AppLanguage.ES -> "Letra no encontrada"
            AppLanguage.FR -> "Paroles introuvables"
            AppLanguage.ID -> "Lirik tidak ditemukan"
            AppLanguage.IT -> "Testo non trovato"
            AppLanguage.PL -> "Nie znaleziono tekstu"
            AppLanguage.PT -> "Letra não encontrada"
            AppLanguage.KO -> "가사를 찾을 수 없습니다"
        }

    val changeSearchParamsButton: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить параметры поиска"
            AppLanguage.EN -> "Change search parameters"
            AppLanguage.ZH_TW -> "變更搜尋條件"
            AppLanguage.JA -> "検索条件を変更"
            AppLanguage.DE -> "Suchparameter ändern"
            AppLanguage.ES -> "Cambiar parámetros de búsqueda"
            AppLanguage.FR -> "Modifier les paramètres de recherche"
            AppLanguage.ID -> "Ubah parameter pencarian"
            AppLanguage.IT -> "Modifica parametri di ricerca"
            AppLanguage.PL -> "Zmień parametry wyszukiwania"
            AppLanguage.PT -> "Alterar parâmetros de busca"
            AppLanguage.KO -> "검색 조건 변경"
        }

    val findLyricsManuallyButton: String
        get() = when (language) {
            AppLanguage.RU -> "Найти текст вручную"
            AppLanguage.EN -> "Find lyrics manually"
            AppLanguage.ZH_TW -> "手動搜尋歌詞"
            AppLanguage.JA -> "手動で歌詞を検索"
            AppLanguage.DE -> "Songtext manuell suchen"
            AppLanguage.ES -> "Buscar letra manualmente"
            AppLanguage.FR -> "Rechercher les paroles manuellement"
            AppLanguage.ID -> "Cari lirik secara manual"
            AppLanguage.IT -> "Cerca testo manualmente"
            AppLanguage.PL -> "Szukaj tekstu ręcznie"
            AppLanguage.PT -> "Buscar letra manualmente"
            AppLanguage.KO -> "가사 직접 찾기"
        }

    val findLyricsQuickAction: String
        get() = when (language) {
            AppLanguage.RU -> "Найти текст"
            AppLanguage.EN -> "Find lyrics"
            AppLanguage.ZH_TW -> "搜尋歌詞"
            AppLanguage.JA -> "歌詞を検索"
            AppLanguage.DE -> "Songtext suchen"
            AppLanguage.ES -> "Buscar letra"
            AppLanguage.FR -> "Trouver les paroles"
            AppLanguage.ID -> "Cari lirik"
            AppLanguage.IT -> "Trova testo"
            AppLanguage.PL -> "Znajdź tekst"
            AppLanguage.PT -> "Buscar letra"
            AppLanguage.KO -> "가사 찾기"
        }

    val lyricsNotFoundEmptySubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Автоматический поиск не дал результатов. Вы можете найти текст вручную."
            AppLanguage.EN -> "Automatic search found no results. You can find lyrics manually."
            AppLanguage.ZH_TW -> "自動搜尋未找到結果。您可以手動尋找歌詞。"
            AppLanguage.JA -> "自動検索で見つかりませんでした。手動で歌詞を検索できます。"
            AppLanguage.DE -> "Die automatische Suche ergab keine Treffer. Sie können den Songtext manuell suchen."
            AppLanguage.ES -> "La búsqueda automática no encontró resultados. Puedes buscar la letra manualmente."
            AppLanguage.FR -> "La recherche automatique n'a rien donné. Vous pouvez chercher les paroles manuellement."
            AppLanguage.ID -> "Pencarian otomatis tidak menemukan hasil. Anda dapat mencari lirik secara manual."
            AppLanguage.IT -> "La ricerca automatica non ha prodotto risultati. Puoi cercare il testo manualmente."
            AppLanguage.PL -> "Wyszukiwanie automatyczne nie dało wyników. Możesz wyszukać tekst ręcznie."
            AppLanguage.PT -> "A busca automática não encontrou resultados. Você pode buscar a letra manualmente."
            AppLanguage.KO -> "자동 검색 결과를 찾을 수 없습니다. 가사를 직접 찾아볼 수 있습니다."
        }

    val lyricsHiddenForTrackTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Текст скрыт для этого трека"
            AppLanguage.EN -> "Lyrics hidden for this track"
            AppLanguage.ZH_TW -> "已隱藏此曲目的歌詞"
            AppLanguage.JA -> "この曲の歌詞は非表示になっています"
            AppLanguage.DE -> "Songtext für diesen Titel ausgeblendet"
            AppLanguage.ES -> "Letra oculta para esta pista"
            AppLanguage.FR -> "Paroles masquées pour ce titre"
            AppLanguage.ID -> "Lirik disembunyikan untuk lagu ini"
            AppLanguage.IT -> "Testo nascosto per questo brano"
            AppLanguage.PL -> "Tekst ukryty dla tego utworu"
            AppLanguage.PT -> "Letra oculta para esta faixa"
            AppLanguage.KO -> "이 곡의 가사가 숨겨져 있습니다"
        }

    val chooseSuitableLyricsSheetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выберите подходящий текст"
            AppLanguage.EN -> "Choose suitable lyrics"
            AppLanguage.ZH_TW -> "選擇合適的歌詞"
            AppLanguage.JA -> "適切な歌詞を選択"
            AppLanguage.DE -> "Passenden Songtext wählen"
            AppLanguage.ES -> "Elige la letra adecuada"
            AppLanguage.FR -> "Choisir les paroles appropriées"
            AppLanguage.ID -> "Pilih lirik yang sesuai"
            AppLanguage.IT -> "Scegli il testo adatto"
            AppLanguage.PL -> "Wybierz odpowiedni tekst"
            AppLanguage.PT -> "Escolha a letra adequada"
            AppLanguage.KO -> "알맞은 가사 선택"
        }

    val searchingMoreAlternativesLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Ищем ещё…"
            AppLanguage.EN -> "Searching for more…"
            AppLanguage.ZH_TW -> "正在搜尋更多…"
            AppLanguage.JA -> "さらに検索中…"
            AppLanguage.DE -> "Weitere werden gesucht…"
            AppLanguage.ES -> "Buscando más…"
            AppLanguage.FR -> "Recherche d'autres résultats…"
            AppLanguage.ID -> "Mencari lainnya…"
            AppLanguage.IT -> "Ricerca di altri risultati…"
            AppLanguage.PL -> "Szukamy więcej…"
            AppLanguage.PT -> "Procurando mais…"
            AppLanguage.KO -> "더 찾는 중…"
        }

    fun formatAlternativesFoundCount(count: Int): String {
        val forms = when (language) {
            AppLanguage.RU -> PluralForms(
                one = "%1\$d вариант найден",
                few = "%1\$d варианта найдено",
                many = "%1\$d вариантов найдено",
                other = "%1\$d варианта найдено"
            )
            AppLanguage.EN -> PluralForms(
                one = "%1\$d variant found",
                other = "%1\$d variants found"
            )
            AppLanguage.ZH_TW -> PluralForms(other = "已找到 %1\$d 個版本")
            AppLanguage.JA -> PluralForms(other = "%1\$d 件の候補が見つかりました")
            AppLanguage.DE -> PluralForms(
                one = "%1\$d Variante gefunden",
                other = "%1\$d Varianten gefunden"
            )
            AppLanguage.ES -> PluralForms(
                one = "%1\$d variante encontrada",
                many = "%1\$d de variantes encontradas",
                other = "%1\$d variantes encontradas"
            )
            AppLanguage.FR -> PluralForms(
                one = "%1\$d variante trouvée",
                many = "%1\$d de variantes trouvées",
                other = "%1\$d variantes trouvées"
            )
            AppLanguage.ID -> PluralForms(other = "%1\$d varian ditemukan")
            AppLanguage.IT -> PluralForms(
                one = "%1\$d variante trovata",
                many = "%1\$d di varianti trovate",
                other = "%1\$d varianti trovate"
            )
            AppLanguage.PL -> PluralForms(
                one = "Znaleziono %1\$d wariant",
                few = "Znaleziono %1\$d warianty",
                many = "Znaleziono %1\$d wariantów",
                other = "Znaleziono %1\$d wariantu"
            )
            AppLanguage.PT -> PluralForms(
                one = "%1\$d variante encontrada",
                many = "%1\$d de variantes encontradas",
                other = "%1\$d variantes encontradas"
            )
            AppLanguage.KO -> PluralForms(other = "%1\$d개의 버전 찾음")
        }
        return forms.format(language, count)
    }

    fun formatLyricsLineCount(count: Int): String {
        val forms = when (language) {
            AppLanguage.RU -> PluralForms(
                one = "%1\$d строка",
                few = "%1\$d строки",
                many = "%1\$d строк",
                other = "%1\$d строки"
            )
            AppLanguage.EN -> PluralForms(
                one = "%1\$d line",
                other = "%1\$d lines"
            )
            AppLanguage.ZH_TW -> PluralForms(other = "%1\$d 行")
            AppLanguage.JA -> PluralForms(other = "%1\$d 行")
            AppLanguage.DE -> PluralForms(
                one = "%1\$d Zeile",
                other = "%1\$d Zeilen"
            )
            AppLanguage.ES -> PluralForms(
                one = "%1\$d línea",
                many = "%1\$d de líneas",
                other = "%1\$d líneas"
            )
            AppLanguage.FR -> PluralForms(
                one = "%1\$d ligne",
                many = "%1\$d de lignes",
                other = "%1\$d lignes"
            )
            AppLanguage.ID -> PluralForms(other = "%1\$d baris")
            AppLanguage.IT -> PluralForms(
                one = "%1\$d riga",
                many = "%1\$d di righe",
                other = "%1\$d righe"
            )
            AppLanguage.PL -> PluralForms(
                one = "%1\$d wiersz",
                few = "%1\$d wiersze",
                many = "%1\$d wierszy",
                other = "%1\$d wiersza"
            )
            AppLanguage.PT -> PluralForms(
                one = "%1\$d linha",
                many = "%1\$d de linhas",
                other = "%1\$d linhas"
            )
            AppLanguage.KO -> PluralForms(other = "%1\$d줄")
        }
        return forms.format(language, count)
    }

    val currentActiveLyricsBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Сейчас"
            AppLanguage.EN -> "Current"
            AppLanguage.ZH_TW -> "目前使用"
            AppLanguage.JA -> "現在"
            AppLanguage.DE -> "Aktuell"
            AppLanguage.ES -> "Actual"
            AppLanguage.FR -> "Actuel"
            AppLanguage.ID -> "Saat ini"
            AppLanguage.IT -> "Attuale"
            AppLanguage.PL -> "Teraz"
            AppLanguage.PT -> "Atual"
            AppLanguage.KO -> "현재"
        }

    val pinnedLyricsBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Выбрано вручную"
            AppLanguage.EN -> "Pinned"
            AppLanguage.ZH_TW -> "手動釘選"
            AppLanguage.JA -> "固定済み"
            AppLanguage.DE -> "Angepinnt"
            AppLanguage.ES -> "Fijada"
            AppLanguage.FR -> "Épinglé"
            AppLanguage.ID -> "Disematkan"
            AppLanguage.IT -> "Fissato"
            AppLanguage.PL -> "Przypięty"
            AppLanguage.PT -> "Fixada"
            AppLanguage.KO -> "고정됨"
        }

    val syncTypeWordByWordBadge: String
        get() = when (language) {
            AppLanguage.RU -> "По словам"
            AppLanguage.EN -> "Word-by-word"
            AppLanguage.ZH_TW -> "逐字同步"
            AppLanguage.JA -> "単語同期"
            AppLanguage.DE -> "Wort für Wort"
            AppLanguage.ES -> "Por palabras"
            AppLanguage.FR -> "Mot à mot"
            AppLanguage.ID -> "Per kata"
            AppLanguage.IT -> "Parola per parola"
            AppLanguage.PL -> "Słowo po słowie"
            AppLanguage.PT -> "Por palavras"
            AppLanguage.KO -> "단어별 동기화"
        }

    val syncTypeLineByLineBadge: String
        get() = when (language) {
            AppLanguage.RU -> "По строкам"
            AppLanguage.EN -> "Line-by-line"
            AppLanguage.ZH_TW -> "逐行同步"
            AppLanguage.JA -> "行同期"
            AppLanguage.DE -> "Zeile für Zeile"
            AppLanguage.ES -> "Por líneas"
            AppLanguage.FR -> "Ligne par ligne"
            AppLanguage.ID -> "Per baris"
            AppLanguage.IT -> "Riga per riga"
            AppLanguage.PL -> "Wiersz po wierszu"
            AppLanguage.PT -> "Por linhas"
            AppLanguage.KO -> "줄별 동기화"
        }

    val syncTypeUnsyncedBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Без синхронизации"
            AppLanguage.EN -> "Unsynced"
            AppLanguage.ZH_TW -> "無同步"
            AppLanguage.JA -> "同期なし"
            AppLanguage.DE -> "Ohne Synchronisation"
            AppLanguage.ES -> "Sin sincronizar"
            AppLanguage.FR -> "Non synchronisé"
            AppLanguage.ID -> "Tanpa sinkronisasi"
            AppLanguage.IT -> "Non sincronizzato"
            AppLanguage.PL -> "Bez synchronizacji"
            AppLanguage.PT -> "Sem sincronização"
            AppLanguage.KO -> "동기화 없음"
        }

    val matchQualityHighBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Высокое совпадение"
            AppLanguage.EN -> "High match"
            AppLanguage.ZH_TW -> "高符合度"
            AppLanguage.JA -> "一致度: 高"
            AppLanguage.DE -> "Hohe Übereinstimmung"
            AppLanguage.ES -> "Coincidencia alta"
            AppLanguage.FR -> "Correspondance élevée"
            AppLanguage.ID -> "Kecocokan tinggi"
            AppLanguage.IT -> "Corrispondenza alta"
            AppLanguage.PL -> "Wysokie dopasowanie"
            AppLanguage.PT -> "Alta correspondência"
            AppLanguage.KO -> "일치도 높음"
        }

    val matchQualityMediumBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Среднее совпадение"
            AppLanguage.EN -> "Medium match"
            AppLanguage.ZH_TW -> "中符合度"
            AppLanguage.JA -> "一致度: 中"
            AppLanguage.DE -> "Mittlere Übereinstimmung"
            AppLanguage.ES -> "Coincidencia media"
            AppLanguage.FR -> "Correspondance moyenne"
            AppLanguage.ID -> "Kecocokan sedang"
            AppLanguage.IT -> "Corrispondenza media"
            AppLanguage.PL -> "Średnie dopasowanie"
            AppLanguage.PT -> "Média correspondência"
            AppLanguage.KO -> "일치도 보통"
        }

    val matchQualityLowBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Низкое совпадение"
            AppLanguage.EN -> "Low match"
            AppLanguage.ZH_TW -> "低符合度"
            AppLanguage.JA -> "一致度: 低"
            AppLanguage.DE -> "Geringe Übereinstimmung"
            AppLanguage.ES -> "Coincidencia baja"
            AppLanguage.FR -> "Correspondance faible"
            AppLanguage.ID -> "Kecocokan rendah"
            AppLanguage.IT -> "Corrispondenza bassa"
            AppLanguage.PL -> "Niskie dopasowanie"
            AppLanguage.PT -> "Baixa correspondência"
            AppLanguage.KO -> "일치도 낮음"
        }

    val editSearchQueryHeader: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить запрос"
            AppLanguage.EN -> "Edit search query"
            AppLanguage.ZH_TW -> "編輯搜尋條件"
            AppLanguage.JA -> "検索クエリを編集"
            AppLanguage.DE -> "Suchanfrage bearbeiten"
            AppLanguage.ES -> "Editar consulta"
            AppLanguage.FR -> "Modifier la requête"
            AppLanguage.ID -> "Ubah kueri pencarian"
            AppLanguage.IT -> "Modifica ricerca"
            AppLanguage.PL -> "Zmień zapytanie"
            AppLanguage.PT -> "Editar consulta"
            AppLanguage.KO -> "검색어 수정"
        }

    val searchTrackTitleFieldLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Название трека"
            AppLanguage.EN -> "Track title"
            AppLanguage.ZH_TW -> "歌曲名稱"
            AppLanguage.JA -> "曲名"
            AppLanguage.DE -> "Titelname"
            AppLanguage.ES -> "Título de la canción"
            AppLanguage.FR -> "Titre du morceau"
            AppLanguage.ID -> "Judul lagu"
            AppLanguage.IT -> "Titolo del brano"
            AppLanguage.PL -> "Tytuł utworu"
            AppLanguage.PT -> "Título da faixa"
            AppLanguage.KO -> "곡 제목"
        }

    val searchArtistFieldLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Исполнитель"
            AppLanguage.EN -> "Artist"
            AppLanguage.ZH_TW -> "演出者"
            AppLanguage.JA -> "アーティスト"
            AppLanguage.DE -> "Künstler"
            AppLanguage.ES -> "Artista"
            AppLanguage.FR -> "Artiste"
            AppLanguage.ID -> "Artis"
            AppLanguage.IT -> "Artista"
            AppLanguage.PL -> "Wykonawca"
            AppLanguage.PT -> "Artista"
            AppLanguage.KO -> "아티스트"
        }

    val searchLyricsButton: String
        get() = when (language) {
            AppLanguage.RU -> "Искать"
            AppLanguage.EN -> "Search"
            AppLanguage.ZH_TW -> "搜尋"
            AppLanguage.JA -> "検索"
            AppLanguage.DE -> "Suchen"
            AppLanguage.ES -> "Buscar"
            AppLanguage.FR -> "Rechercher"
            AppLanguage.ID -> "Cari"
            AppLanguage.IT -> "Cerca"
            AppLanguage.PL -> "Szukaj"
            AppLanguage.PT -> "Buscar"
            AppLanguage.KO -> "검색"
        }

    val showMoreLinesButton: String
        get() = when (language) {
            AppLanguage.RU -> "Показать больше"
            AppLanguage.EN -> "Show more"
            AppLanguage.ZH_TW -> "顯示更多"
            AppLanguage.JA -> "もっと見る"
            AppLanguage.DE -> "Mehr anzeigen"
            AppLanguage.ES -> "Mostrar más"
            AppLanguage.FR -> "Afficher plus"
            AppLanguage.ID -> "Tampilkan lebih banyak"
            AppLanguage.IT -> "Mostra altro"
            AppLanguage.PL -> "Pokaż więcej"
            AppLanguage.PT -> "Mostrar mais"
            AppLanguage.KO -> "더 보기"
        }

    val showLessLinesButton: String
        get() = when (language) {
            AppLanguage.RU -> "Свернуть"
            AppLanguage.EN -> "Show less"
            AppLanguage.ZH_TW -> "收起"
            AppLanguage.JA -> "折りたたむ"
            AppLanguage.DE -> "Weniger anzeigen"
            AppLanguage.ES -> "Mostrar menos"
            AppLanguage.FR -> "Réduire"
            AppLanguage.ID -> "Tampilkan lebih sedikit"
            AppLanguage.IT -> "Mostra meno"
            AppLanguage.PL -> "Zwiń"
            AppLanguage.PT -> "Mostrar menos"
            AppLanguage.KO -> "접기"
        }

    val useThisLyricsButton: String
        get() = when (language) {
            AppLanguage.RU -> "Использовать этот"
            AppLanguage.EN -> "Use this"
            AppLanguage.ZH_TW -> "使用此歌詞"
            AppLanguage.JA -> "この歌詞を使用"
            AppLanguage.DE -> "Diesen verwenden"
            AppLanguage.ES -> "Usar esta"
            AppLanguage.FR -> "Utiliser celui-ci"
            AppLanguage.ID -> "Gunakan ini"
            AppLanguage.IT -> "Usa questo"
            AppLanguage.PL -> "Użyj tego"
            AppLanguage.PT -> "Usar esta"
            AppLanguage.KO -> "이 가사 사용"
        }

    val restoreAutoLyricsChoiceButton: String
        get() = when (language) {
            AppLanguage.RU -> "Вернуть автоматический выбор"
            AppLanguage.EN -> "Restore automatic selection"
            AppLanguage.ZH_TW -> "恢復自動選擇"
            AppLanguage.JA -> "自動選択に戻す"
            AppLanguage.DE -> "Automatische Auswahl wiederherstellen"
            AppLanguage.ES -> "Restaurar selección automática"
            AppLanguage.FR -> "Rétablir la sélection automatique"
            AppLanguage.ID -> "Kembalikan pilihan otomatis"
            AppLanguage.IT -> "Ripristina selezione automatica"
            AppLanguage.PL -> "Przywróć automatyczny wybór"
            AppLanguage.PT -> "Restaurar seleção automática"
            AppLanguage.KO -> "자동 선택으로 복원"
        }

    val hideLyricsForTrackButton: String
        get() = when (language) {
            AppLanguage.RU -> "Нет подходящего: скрыть текст для этого трека"
            AppLanguage.EN -> "No match: hide lyrics for this track"
            AppLanguage.ZH_TW -> "無合適結果：隱藏此曲目的歌詞"
            AppLanguage.JA -> "該当なし: この曲の歌詞を非表示にする"
            AppLanguage.DE -> "Kein Treffer: Songtext für diesen Titel ausblenden"
            AppLanguage.ES -> "Sin coincidencia: ocultar letra para esta pista"
            AppLanguage.FR -> "Aucun résultat : masquer les paroles pour ce titre"
            AppLanguage.ID -> "Tidak ada yang cocok: sembunyikan lirik lagu ini"
            AppLanguage.IT -> "Nessun risultato: nascondi testo per questo brano"
            AppLanguage.PL -> "Brak dopasowania: ukryj tekst dla tego utworu"
            AppLanguage.PT -> "Sem correspondência: ocultar letra desta faixa"
            AppLanguage.KO -> "일치 항목 없음: 이 곡의 가사 숨기기"
        }

    val resetLyricsChoiceMediaInfoButton: String
        get() = when (language) {
            AppLanguage.RU -> "Текст песни: сбросить выбор"
            AppLanguage.EN -> "Lyrics: reset selection"
            AppLanguage.ZH_TW -> "歌詞：重設選擇"
            AppLanguage.JA -> "歌詞: 選択をリセット"
            AppLanguage.DE -> "Songtext: Auswahl zurücksetzen"
            AppLanguage.ES -> "Letra: restablecer selección"
            AppLanguage.FR -> "Paroles : réinitialiser le choix"
            AppLanguage.ID -> "Lirik: atur ulang pilihan"
            AppLanguage.IT -> "Testo: ripristina scelta"
            AppLanguage.PL -> "Tekst utworu: zresetuj wybór"
            AppLanguage.PT -> "Letra: redefinir escolha"
            AppLanguage.KO -> "가사: 선택 초기화"
        }

    val noAlternativeLyricsFoundText: String
        get() = when (language) {
            AppLanguage.RU -> "Подходящие варианты не найдены. Попробуйте изменить запрос."
            AppLanguage.EN -> "No suitable variants found. Try editing the search query."
            AppLanguage.ZH_TW -> "找不到合適的歌詞版本，請嘗試修改搜尋條件。"
            AppLanguage.JA -> "適切な候補が見つかりませんでした。検索条件を変更してみてください。"
            AppLanguage.DE -> "Keine passenden Varianten gefunden. Versuchen Sie, die Suchanfrage zu ändern."
            AppLanguage.ES -> "No se encontraron variantes adecuadas. Intenta modificar la consulta."
            AppLanguage.FR -> "Aucune variante appropriée trouvée. Essayez de modifier la requête."
            AppLanguage.ID -> "Varian yang sesuai tidak ditemukan. Coba ubah kueri pencarian."
            AppLanguage.IT -> "Nessuna variante adatta trovata. Prova a modificare la ricerca."
            AppLanguage.PL -> "Nie znaleziono odpowiednich wariantów. Spróbuj zmienić zapytanie."
            AppLanguage.PT -> "Nenhuma variante adequada encontrada. Tente alterar a consulta."
            AppLanguage.KO -> "적합한 가사를 찾지 못했습니다. 검색어를 수정해 보세요."
        }

    fun formatDurationDeltaSec(deltaSec: Int): String {
        val absDelta = kotlin.math.abs(deltaSec)
        val unit = when (language) {
            AppLanguage.RU -> "с"
            AppLanguage.ZH_TW, AppLanguage.JA -> "秒"
            AppLanguage.KO -> "초"
            else -> "s"
        }
        return when {
            absDelta <= 2 -> "±$absDelta $unit"
            deltaSec > 0 -> "+$deltaSec $unit"
            else -> "$deltaSec $unit"
        }
    }

    fun lyricsScriptTypeLabel(scriptCode: String): String = when (scriptCode) {
        "CYRILLIC" -> when (language) {
            AppLanguage.RU -> "Кириллица"
            AppLanguage.EN -> "Cyrillic"
            AppLanguage.ZH_TW -> "西里爾文"
            AppLanguage.JA -> "キリル文字"
            AppLanguage.DE -> "Kyrillisch"
            AppLanguage.ES -> "Cirílico"
            AppLanguage.FR -> "Cyrillique"
            AppLanguage.ID -> "Sirilik"
            AppLanguage.IT -> "Cirillico"
            AppLanguage.PL -> "Cyrylica"
            AppLanguage.PT -> "Cirílico"
            AppLanguage.KO -> "키릴 문자"
        }
        "LATIN" -> when (language) {
            AppLanguage.RU -> "Латиница"
            AppLanguage.EN -> "Latin"
            AppLanguage.ZH_TW -> "拉丁文"
            AppLanguage.JA -> "ラテン文字"
            AppLanguage.DE -> "Lateinisch"
            AppLanguage.ES -> "Latino"
            AppLanguage.FR -> "Latin"
            AppLanguage.ID -> "Latin"
            AppLanguage.IT -> "Latino"
            AppLanguage.PL -> "Łacinka"
            AppLanguage.PT -> "Latino"
            AppLanguage.KO -> "라틴 문자"
        }
        "CJK_JAPANESE" -> when (language) {
            AppLanguage.RU -> "Японский"
            AppLanguage.EN -> "Japanese"
            AppLanguage.ZH_TW -> "日文"
            AppLanguage.JA -> "日本語"
            AppLanguage.DE -> "Japanisch"
            AppLanguage.ES -> "Japonés"
            AppLanguage.FR -> "Japonais"
            AppLanguage.ID -> "Jepang"
            AppLanguage.IT -> "Giapponese"
            AppLanguage.PL -> "Japoński"
            AppLanguage.PT -> "Japonês"
            AppLanguage.KO -> "일본어"
        }
        "CJK_CHINESE" -> when (language) {
            AppLanguage.RU -> "Китайский"
            AppLanguage.EN -> "Chinese"
            AppLanguage.ZH_TW -> "中文"
            AppLanguage.JA -> "中国語"
            AppLanguage.DE -> "Chinesisch"
            AppLanguage.ES -> "Chino"
            AppLanguage.FR -> "Chinois"
            AppLanguage.ID -> "Mandarin"
            AppLanguage.IT -> "Cinese"
            AppLanguage.PL -> "Chiński"
            AppLanguage.PT -> "Chinês"
            AppLanguage.KO -> "중국어"
        }
        "HANGUL" -> when (language) {
            AppLanguage.RU -> "Корейский"
            AppLanguage.EN -> "Korean"
            AppLanguage.ZH_TW -> "韓文"
            AppLanguage.JA -> "韓国語"
            AppLanguage.DE -> "Koreanisch"
            AppLanguage.ES -> "Coreano"
            AppLanguage.FR -> "Coréen"
            AppLanguage.ID -> "Korea"
            AppLanguage.IT -> "Coreano"
            AppLanguage.PL -> "Koreański"
            AppLanguage.PT -> "Coreano"
            AppLanguage.KO -> "한국어"
        }
        else -> when (language) {
            AppLanguage.RU -> "Текст"
            AppLanguage.EN -> "Text"
            AppLanguage.ZH_TW -> "文字"
            AppLanguage.JA -> "テキスト"
            AppLanguage.DE -> "Text"
            AppLanguage.ES -> "Texto"
            AppLanguage.FR -> "Texte"
            AppLanguage.ID -> "Teks"
            AppLanguage.IT -> "Testo"
            AppLanguage.PL -> "Tekst"
            AppLanguage.PT -> "Texto"
            AppLanguage.KO -> "텍스트"
        }
    }

    val notifLyricsPinnedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выбранный текст закреплён"
            AppLanguage.EN -> "Selected lyrics pinned"
            AppLanguage.ZH_TW -> "已釘選所選歌詞"
            AppLanguage.JA -> "選択した歌詞を固定しました"
            AppLanguage.DE -> "Ausgewählter Songtext angepinnt"
            AppLanguage.ES -> "Letra seleccionada fijada"
            AppLanguage.FR -> "Paroles sélectionnées épinglées"
            AppLanguage.ID -> "Lirik terpilih disematkan"
            AppLanguage.IT -> "Testo selezionato fissato"
            AppLanguage.PL -> "Wybrany tekst został przypięty"
            AppLanguage.PT -> "Letra selecionada fixada"
            AppLanguage.KO -> "선택한 가사가 고정되었습니다"
        }

    val notifLyricsChoiceResetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Автоматический выбор текста восстановлен"
            AppLanguage.EN -> "Automatic lyrics selection restored"
            AppLanguage.ZH_TW -> "已恢復自動選擇歌詞"
            AppLanguage.JA -> "歌詞の自動選択を復元しました"
            AppLanguage.DE -> "Automatische Songtext-Auswahl wiederhergestellt"
            AppLanguage.ES -> "Selección automática de letra restaurada"
            AppLanguage.FR -> "Sélection automatique des paroles rétablie"
            AppLanguage.ID -> "Pilihan lirik otomatis dipulihkan"
            AppLanguage.IT -> "Selezione automatica del testo ripristinata"
            AppLanguage.PL -> "Przywrócono automatyczny wybór tekstu"
            AppLanguage.PT -> "Seleção automática de letra restaurada"
            AppLanguage.KO -> "자동 가사 선택이 복원되었습니다"
        }

    val notifLyricsHiddenForTrackTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Текст скрыт для этого трека"
            AppLanguage.EN -> "Lyrics hidden for this track"
            AppLanguage.ZH_TW -> "已隱藏此曲目的歌詞"
            AppLanguage.JA -> "この曲の歌詞を非表示にしました"
            AppLanguage.DE -> "Songtext für diesen Titel ausgeblendet"
            AppLanguage.ES -> "Letra oculta para esta pista"
            AppLanguage.FR -> "Paroles masquées pour ce titre"
            AppLanguage.ID -> "Lirik disembunyikan untuk lagu ini"
            AppLanguage.IT -> "Testo nascosto per questo brano"
            AppLanguage.PL -> "Ukryto tekst dla tego utworu"
            AppLanguage.PT -> "Letra ocultada para esta faixa"
            AppLanguage.KO -> "이 곡의 가사를 숨겼습니다"
        }

    val albumMetadataScreenTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Метаданные альбома"
            AppLanguage.EN -> "Album Metadata"
            AppLanguage.ZH_TW -> "專輯中繼資料"
            AppLanguage.JA -> "アルバムのメタデータ"
            AppLanguage.DE -> "Album-Metadaten"
            AppLanguage.ES -> "Metadatos del álbum"
            AppLanguage.FR -> "Métadonnées de l'album"
            AppLanguage.ID -> "Metadata Album"
            AppLanguage.IT -> "Metadati dell'album"
            AppLanguage.PL -> "Metadane albumu"
            AppLanguage.PT -> "Metadados do álbum"
            AppLanguage.KO -> "앨범 메타데이터"
        }

    val unknownArtistMetadataScreenTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Метаданные треков"
            AppLanguage.EN -> "Track Metadata"
            AppLanguage.ZH_TW -> "曲目中繼資料"
            AppLanguage.JA -> "トラックのメタデータ"
            AppLanguage.DE -> "Titel-Metadaten"
            AppLanguage.ES -> "Metadatos de pistas"
            AppLanguage.FR -> "Métadonnées des pistes"
            AppLanguage.ID -> "Metadata Trek"
            AppLanguage.IT -> "Metadati dei brani"
            AppLanguage.PL -> "Metadane utworów"
            AppLanguage.PT -> "Metadados das faixas"
            AppLanguage.KO -> "트랙 메타데이터"
        }

    val tagEditArtistAndCoverAction: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить автора и обложку"
            AppLanguage.EN -> "Edit Artist & Cover"
            AppLanguage.ZH_TW -> "修改演出者與封面"
            AppLanguage.JA -> "アーティストとカバーを変更"
            AppLanguage.DE -> "Künstler & Cover ändern"
            AppLanguage.ES -> "Cambiar artista y portada"
            AppLanguage.FR -> "Modifier l'artiste et la pochette"
            AppLanguage.ID -> "Ubah Artis & Sampul"
            AppLanguage.IT -> "Modifica artista e copertina"
            AppLanguage.PL -> "Zmień wykonawcę i okładkę"
            AppLanguage.PT -> "Alterar artista e capa"
            AppLanguage.KO -> "아티스트 및 커버 변경"
        }

    val tagAutoNumberMenuAction: String
        get() = when (language) {
            AppLanguage.RU -> "Автозаполнение по порядку"
            AppLanguage.EN -> "Auto-number sequentially"
            AppLanguage.ZH_TW -> "按順序自動編號"
            AppLanguage.JA -> "順番にトラック番号を付与"
            AppLanguage.DE -> "Fortlaufend nummerieren"
            AppLanguage.ES -> "Autonumerar en orden"
            AppLanguage.FR -> "Numéroter dans l'ordre"
            AppLanguage.ID -> "Isi nomor urut otomatis"
            AppLanguage.IT -> "Numera in ordine"
            AppLanguage.PL -> "Ponumeruj po kolei"
            AppLanguage.PT -> "Numerar em ordem"
            AppLanguage.KO -> "순서대로 번호 자동 부여"
        }

    val tagAutoNumberConfirmTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Автозаполнение номеров дорожек"
            AppLanguage.EN -> "Sequential Track Numbering"
            AppLanguage.ZH_TW -> "按順序自動填入曲目編號"
            AppLanguage.JA -> "トラック番号の連番書き込み"
            AppLanguage.DE -> "Fortlaufende Titelnummerierung"
            AppLanguage.ES -> "Numeración secuencial de pistas"
            AppLanguage.FR -> "Numérotation séquentielle des pistes"
            AppLanguage.ID -> "Penomoran Urut Otomatis"
            AppLanguage.IT -> "Numerazione sequenziale tracce"
            AppLanguage.PL -> "Kolejna numeracja utworów"
            AppLanguage.PT -> "Numeração sequencial de faixas"
            AppLanguage.KO -> "트랙 번호 순서대로 기록"
        }

    fun tagAutoNumberConfirmMessage(total: Int): String = when (language) {
        AppLanguage.RU -> "Проставить номера дорожек с 1 по $total (всего $total) и записать в файлы?"
        AppLanguage.EN -> "Assign track numbers 1 to $total (total $total) and write them to the audio files?"
        AppLanguage.ZH_TW -> "要將曲目編號設為 1 至 $total（共 $total 首）並寫入檔案嗎？"
        AppLanguage.JA -> "トラック番号を 1 から $total（全 $total 曲）に設定してファイルへ書き込みますか？"
        AppLanguage.DE -> "Titelnummern 1 bis $total (gesamt $total) zuweisen und in die Dateien schreiben?"
        AppLanguage.ES -> "¿Asignar números de pista del 1 al $total (total $total) y escribirlos en los archivos?"
        AppLanguage.FR -> "Attribuer les numéros de piste de 1 à $total (total $total) et les écrire dans les fichiers ?"
        AppLanguage.ID -> "Tetapkan nomor trek 1 hingga $total (total $total) dan tulis ke file?"
        AppLanguage.IT -> "Assegnare i numeri di traccia da 1 a $total (totale $total) e scriverli nei file?"
        AppLanguage.PL -> "Przypisać numery ścieżek od 1 do $total (łącznie $total) i zapisać w plikach?"
        AppLanguage.PT -> "Atribuir números de faixa de 1 a $total (total $total) e gravar nos arquivos?"
        AppLanguage.KO -> "트랙 번호를 1부터 $total(총 $total)까지 지정하여 파일에 기록할까요?"
    }

    val tagReadFailedLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Не удалось прочитать"
            AppLanguage.EN -> "Failed to read"
            AppLanguage.ZH_TW -> "無法讀取"
            AppLanguage.JA -> "読み取り失敗"
            AppLanguage.DE -> "Lesen fehlgeschlagen"
            AppLanguage.ES -> "No se pudo leer"
            AppLanguage.FR -> "Lecture impossible"
            AppLanguage.ID -> "Gagal membaca"
            AppLanguage.IT -> "Impossibile leggere"
            AppLanguage.PL -> "Nie udało się odczytać"
            AppLanguage.PT -> "Não foi possível ler"
            AppLanguage.KO -> "읽기 실패"
        }

    val tagRowSavedBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Сохранено"
            AppLanguage.EN -> "Saved"
            AppLanguage.ZH_TW -> "已儲存"
            AppLanguage.JA -> "保存済み"
            AppLanguage.DE -> "Gespeichert"
            AppLanguage.ES -> "Guardado"
            AppLanguage.FR -> "Enregistré"
            AppLanguage.ID -> "Tersimpan"
            AppLanguage.IT -> "Salvato"
            AppLanguage.PL -> "Zapisano"
            AppLanguage.PT -> "Salvo"
            AppLanguage.KO -> "저장됨"
        }

    val tagUndoWriteBannerText: String
        get() = when (language) {
            AppLanguage.RU -> "Изменения записаны в файл"
            AppLanguage.EN -> "Changes written to file"
            AppLanguage.ZH_TW -> "變更已寫入檔案"
            AppLanguage.JA -> "変更をファイルに書き込みました"
            AppLanguage.DE -> "Änderungen in Datei geschrieben"
            AppLanguage.ES -> "Cambios escritos en el archivo"
            AppLanguage.FR -> "Modifications écrites dans le fichier"
            AppLanguage.ID -> "Perubahan ditulis ke file"
            AppLanguage.IT -> "Modifiche scritte nel file"
            AppLanguage.PL -> "Zmiany zapisane w pliku"
            AppLanguage.PT -> "Alterações gravadas no arquivo"
            AppLanguage.KO -> "변경사항이 파일에 기록되었습니다"
        }

    val tagUndoAction: String
        get() = when (language) {
            AppLanguage.RU -> "Отменить"
            AppLanguage.EN -> "Undo"
            AppLanguage.ZH_TW -> "復原"
            AppLanguage.JA -> "元に戻す"
            AppLanguage.DE -> "Rückgängig"
            AppLanguage.ES -> "Deshacer"
            AppLanguage.FR -> "Annuler"
            AppLanguage.ID -> "Urungkan"
            AppLanguage.IT -> "Annulla"
            AppLanguage.PL -> "Cofnij"
            AppLanguage.PT -> "Desfazer"
            AppLanguage.KO -> "실행 취소"
        }

    val tagUndoSuccessToast: String
        get() = when (language) {
            AppLanguage.RU -> "Прежние теги восстановлены в файлах"
            AppLanguage.EN -> "Previous tags restored in files"
            AppLanguage.ZH_TW -> "已還原檔案中的原始標籤"
            AppLanguage.JA -> "元のタグをファイルに復元しました"
            AppLanguage.DE -> "Vorherige Tags in den Dateien wiederhergestellt"
            AppLanguage.ES -> "Etiquetas anteriores restauradas en los archivos"
            AppLanguage.FR -> "Tags précédents restaurés dans les fichiers"
            AppLanguage.ID -> "Tag sebelumnya dipulihkan di file"
            AppLanguage.IT -> "Tag precedenti ripristinati nei file"
            AppLanguage.PL -> "Przywrócono poprzednie tagi w plikach"
            AppLanguage.PT -> "Tags anteriores restauradas nos arquivos"
            AppLanguage.KO -> "이전 태그가 파일에 복원되었습니다"
        }

    fun tagCurrentlyInFileLabel(value: String): String = when (language) {
        AppLanguage.RU -> "Сейчас в файле: $value"
        AppLanguage.EN -> "Currently in file: $value"
        AppLanguage.ZH_TW -> "目前檔案內：$value"
        AppLanguage.JA -> "現在のファイル値: $value"
        AppLanguage.DE -> "Aktuell in Datei: $value"
        AppLanguage.ES -> "Actualmente en el archivo: $value"
        AppLanguage.FR -> "Actuellement dans le fichier : $value"
        AppLanguage.ID -> "Saat ini di file: $value"
        AppLanguage.IT -> "Attualmente nel file: $value"
        AppLanguage.PL -> "Obecnie w pliku: $value"
        AppLanguage.PT -> "Atualmente no arquivo: $value"
        AppLanguage.KO -> "현재 파일 값: $value"
    }

    val tagEmptyValueLabel: String
        get() = when (language) {
            AppLanguage.RU -> "пусто"
            AppLanguage.EN -> "empty"
            AppLanguage.ZH_TW -> "空白"
            AppLanguage.JA -> "空"
            AppLanguage.DE -> "leer"
            AppLanguage.ES -> "vacío"
            AppLanguage.FR -> "vide"
            AppLanguage.ID -> "kosong"
            AppLanguage.IT -> "vuoto"
            AppLanguage.PL -> "puste"
            AppLanguage.PT -> "vazio"
            AppLanguage.KO -> "비어 있음"
        }

    val tagRevertFieldAction: String
        get() = when (language) {
            AppLanguage.RU -> "Вернуть"
            AppLanguage.EN -> "Revert"
            AppLanguage.ZH_TW -> "還原"
            AppLanguage.JA -> "戻す"
            AppLanguage.DE -> "Zurücksetzen"
            AppLanguage.ES -> "Revertir"
            AppLanguage.FR -> "Rétablir"
            AppLanguage.ID -> "Kembalikan"
            AppLanguage.IT -> "Ripristina"
            AppLanguage.PL -> "Przywróć"
            AppLanguage.PT -> "Reverter"
            AppLanguage.KO -> "되돌리기"
        }

    fun tagCoverDimensionsFormat(width: Int, height: Int, format: String): String =
        "${width}×${height}, $format"

    val tagCoverNoEmbeddedLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Нет встроенной обложки"
            AppLanguage.EN -> "No embedded cover"
            AppLanguage.ZH_TW -> "無內嵌封面"
            AppLanguage.JA -> "埋め込みカバーなし"
            AppLanguage.DE -> "Kein eingebettetes Cover"
            AppLanguage.ES -> "Sin portada incrustada"
            AppLanguage.FR -> "Aucune pochette intégrée"
            AppLanguage.ID -> "Tidak ada sampul tertanam"
            AppLanguage.IT -> "Nessuna copertina incorporata"
            AppLanguage.PL -> "Brak osadzonej okładki"
            AppLanguage.PT -> "Sem capa incorporada"
            AppLanguage.KO -> "내장된 커버 없음"
        }

    val tagCoverReplaceFromGalleryAction: String
        get() = when (language) {
            AppLanguage.RU -> "Заменить из галереи"
            AppLanguage.EN -> "Replace from gallery"
            AppLanguage.ZH_TW -> "從相簿替換"
            AppLanguage.JA -> "ギャラリーから置換"
            AppLanguage.DE -> "Aus Galerie ersetzen"
            AppLanguage.ES -> "Reemplazar de la galería"
            AppLanguage.FR -> "Remplacer depuis la galerie"
            AppLanguage.ID -> "Ganti dari galeri"
            AppLanguage.IT -> "Sostituisci dalla galleria"
            AppLanguage.PL -> "Zastąp z galerii"
            AppLanguage.PT -> "Substituir da galeria"
            AppLanguage.KO -> "갤러리에서 교체"
        }

    val tagCoverDeleteAction: String
        get() = when (language) {
            AppLanguage.RU -> "Удалить"
            AppLanguage.EN -> "Remove"
            AppLanguage.ZH_TW -> "移除"
            AppLanguage.JA -> "削除"
            AppLanguage.DE -> "Entfernen"
            AppLanguage.ES -> "Eliminar"
            AppLanguage.FR -> "Supprimer"
            AppLanguage.ID -> "Hapus"
            AppLanguage.IT -> "Rimuovi"
            AppLanguage.PL -> "Usuń"
            AppLanguage.PT -> "Remover"
            AppLanguage.KO -> "삭제"
        }

    val tagCoverBeforeAfterLabel: String
        get() = when (language) {
            AppLanguage.RU -> "было → станет"
            AppLanguage.EN -> "before → after"
            AppLanguage.ZH_TW -> "修改前 → 修改後"
            AppLanguage.JA -> "変更前 → 変更後"
            AppLanguage.DE -> "vorher → nachher"
            AppLanguage.ES -> "antes → después"
            AppLanguage.FR -> "avant → après"
            AppLanguage.ID -> "sebelum → sesudah"
            AppLanguage.IT -> "prima → dopo"
            AppLanguage.PL -> "było → będzie"
            AppLanguage.PT -> "antes → depois"
            AppLanguage.KO -> "변경 전 → 변경 후"
        }

    val tagEmptyTitleWarning: String
        get() = when (language) {
            AppLanguage.RU -> "Поле «Название» пустое — рекомендуется указать название трека"
            AppLanguage.EN -> "Title is empty — specifying a track title is recommended"
            AppLanguage.ZH_TW -> "「標題」欄位為空 — 建議填寫曲目名稱"
            AppLanguage.JA -> "「タイトル」が空です — 曲名の入力を推奨します"
            AppLanguage.DE -> "Feld „Titel“ ist leer — ein Titelname wird empfohlen"
            AppLanguage.ES -> "El campo «Título» está vacío; se recomienda indicar un título"
            AppLanguage.FR -> "Le champ « Titre » est vide — il est recommandé d'indiquer un titre"
            AppLanguage.ID -> "Kolom Judul kosong — disarankan mengisi judul lagu"
            AppLanguage.IT -> "Il campo «Titolo» è vuoto — si consiglia di inserire un titolo"
            AppLanguage.PL -> "Pole „Tytuł” jest puste — zaleca się podanie tytułu utworu"
            AppLanguage.PT -> "O campo «Título» está vazio — recomenda-se informar um título"
            AppLanguage.KO -> "제목란이 비어 있습니다 — 곡 제목 입력을 권장합니다"
        }

    val tagInvalidYearWarning: String
        get() = when (language) {
            AppLanguage.RU -> "Год должен состоять из 4 цифр"
            AppLanguage.EN -> "Year must be 4 digits"
            AppLanguage.ZH_TW -> "年份必須為 4 位數字"
            AppLanguage.JA -> "年は4桁の数字で入力してください"
            AppLanguage.DE -> "Jahr muss vierstellig sein"
            AppLanguage.ES -> "El año debe tener 4 dígitos"
            AppLanguage.FR -> "L'année doit comporter 4 chiffres"
            AppLanguage.ID -> "Tahun harus 4 digit"
            AppLanguage.IT -> "L'anno deve avere 4 cifre"
            AppLanguage.PL -> "Rok musi składać się z 4 cyfr"
            AppLanguage.PT -> "O ano deve ter 4 dígitos"
            AppLanguage.KO -> "연도는 4자리 숫자여야 합니다"
        }

    val tagClearFieldsConfirmTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Очистить теги в файле?"
            AppLanguage.EN -> "Clear tags in file?"
            AppLanguage.ZH_TW -> "要清除檔案中的標籤嗎？"
            AppLanguage.JA -> "ファイル内のタグを消去しますか？"
            AppLanguage.DE -> "Tags in der Datei löschen?"
            AppLanguage.ES -> "¿Borrar etiquetas del archivo?"
            AppLanguage.FR -> "Effacer les tags dans le fichier ?"
            AppLanguage.ID -> "Hapus tag di dalam file?"
            AppLanguage.IT -> "Cancellare i tag nel file?"
            AppLanguage.PL -> "Wyczyścić tagi w pliku?"
            AppLanguage.PT -> "Limpar tags no arquivo?"
            AppLanguage.KO -> "파일에서 태그를 지울까요?"
        }

    fun tagClearFieldsConfirmMessage(fields: String): String = when (language) {
        AppLanguage.RU -> "Вы очистили поля ($fields). Они будут полностью удалены из тегов аудиофайла. Продолжить?"
        AppLanguage.EN -> "You cleared fields ($fields). They will be removed from the audio file's tags. Continue?"
        AppLanguage.ZH_TW -> "您清空了欄位（$fields），這些標籤將從音訊檔案中移除。要繼續嗎？"
        AppLanguage.JA -> "空にした項目（$fields）は音声ファイルのタグから削除されます。続行しますか？"
        AppLanguage.DE -> "Die geleerten Felder ($fields) werden aus den Datei-Tags entfernt. Fortfahren?"
        AppLanguage.ES -> "Los campos vaciados ($fields) se eliminarán de las etiquetas del archivo. ¿Continuar?"
        AppLanguage.FR -> "Les champs vidés ($fields) seront supprimés des tags du fichier audio. Continuer ?"
        AppLanguage.ID -> "Kolom yang dikosongkan ($fields) akan dihapus dari tag file audio. Lanjutkan?"
        AppLanguage.IT -> "I campi svuotati ($fields) verranno rimossi dai tag del file audio. Continuare?"
        AppLanguage.PL -> "Wyczyszczone pola ($fields) zostaną usunięte z tagów pliku audio. Kontynuować?"
        AppLanguage.PT -> "Os campos esvaziados ($fields) serão removidos das tags do arquivo de áudio. Continuar?"
        AppLanguage.KO -> "비운 항목($fields)이 오디오 파일 태그에서 제거됩니다. 계속할까요?"
    }

    val tagDiscardUnsavedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выйти без сохранения?"
            AppLanguage.EN -> "Exit without saving?"
            AppLanguage.ZH_TW -> "不儲存並離開？"
            AppLanguage.JA -> "保存せずに終了しますか？"
            AppLanguage.DE -> "Ohne Speichern beenden?"
            AppLanguage.ES -> "¿Salir sin guardar?"
            AppLanguage.FR -> "Quitter sans enregistrer ?"
            AppLanguage.ID -> "Keluar tanpa menyimpan?"
            AppLanguage.IT -> "Uscire senza salvare?"
            AppLanguage.PL -> "Wyjść bez zapisywania?"
            AppLanguage.PT -> "Sair sem salvar?"
            AppLanguage.KO -> "저장하지 않고 나가시겠습니까?"
        }

    val tagDiscardUnsavedMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Несохранённые изменения тегов будут потеряны."
            AppLanguage.EN -> "Unsaved tag changes will be lost."
            AppLanguage.ZH_TW -> "未儲存的標籤變更將會遺失。"
            AppLanguage.JA -> "未保存のタグ変更は失われます。"
            AppLanguage.DE -> "Ungespeicherte Tag-Änderungen gehen verloren."
            AppLanguage.ES -> "Los cambios de etiquetas no guardados se perderán."
            AppLanguage.FR -> "Les modifications de tags non enregistrées seront perdues."
            AppLanguage.ID -> "Perubahan tag yang belum disimpan akan hilang."
            AppLanguage.IT -> "Le modifiche ai tag non salvate andranno perse."
            AppLanguage.PL -> "Niezapisane zmiany tagów zostaną utracone."
            AppLanguage.PT -> "As alterações de tags não salvas serão perdidas."
            AppLanguage.KO -> "저장하지 않은 태그 변경사항이 손실됩니다."
        }

    val tagDiscardConfirmAction: String
        get() = when (language) {
            AppLanguage.RU -> "Выйти"
            AppLanguage.EN -> "Exit"
            AppLanguage.ZH_TW -> "離開"
            AppLanguage.JA -> "終了"
            AppLanguage.DE -> "Verlassen"
            AppLanguage.ES -> "Salir"
            AppLanguage.FR -> "Quitter"
            AppLanguage.ID -> "Keluar"
            AppLanguage.IT -> "Esci"
            AppLanguage.PL -> "Wyjdź"
            AppLanguage.PT -> "Sair"
            AppLanguage.KO -> "나가기"
        }

    val albumCoverAndArtistSheetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Общая обложка и автор"
            AppLanguage.EN -> "Album Cover & Artist"
            AppLanguage.ZH_TW -> "共同封面與演出者"
            AppLanguage.JA -> "共通カバーとアーティスト"
            AppLanguage.DE -> "Gemeinsames Cover & Künstler"
            AppLanguage.ES -> "Portada y autor comunes"
            AppLanguage.FR -> "Pochette et artiste communs"
            AppLanguage.ID -> "Sampul & Artis Bersama"
            AppLanguage.IT -> "Copertina e autore comuni"
            AppLanguage.PL -> "Wspólna okładka i wykonawca"
            AppLanguage.PT -> "Capa e autor comuns"
            AppLanguage.KO -> "공통 커버 및 아티스트"
        }

    fun tagCurrentlyInFilesLabel(value: String): String = when (language) {
        AppLanguage.RU -> "Сейчас в файлах: $value"
        AppLanguage.EN -> "Currently in files: $value"
        AppLanguage.ZH_TW -> "目前檔案內：$value"
        AppLanguage.JA -> "現在のファイル値: $value"
        AppLanguage.DE -> "Aktuell in Dateien: $value"
        AppLanguage.ES -> "Actualmente en los archivos: $value"
        AppLanguage.FR -> "Actuellement dans les fichiers : $value"
        AppLanguage.ID -> "Saat ini di file: $value"
        AppLanguage.IT -> "Attualmente nei file: $value"
        AppLanguage.PL -> "Obecnie w plikach: $value"
        AppLanguage.PT -> "Atualmente nos arquivos: $value"
        AppLanguage.KO -> "현재 파일 값: $value"
    }

    val tagMixedValuesShort: String
        get() = when (language) {
            AppLanguage.RU -> "Разные значения"
            AppLanguage.EN -> "Mixed values"
            AppLanguage.ZH_TW -> "多個不同值"
            AppLanguage.JA -> "複数の異なる値"
            AppLanguage.DE -> "Verschiedene Werte"
            AppLanguage.ES -> "Varios valores"
            AppLanguage.FR -> "Valeurs multiples"
            AppLanguage.ID -> "Beragam nilai"
            AppLanguage.IT -> "Valori multipli"
            AppLanguage.PL -> "Różne wartości"
            AppLanguage.PT -> "Vários valores"
            AppLanguage.KO -> "서로 다른 값"
        }

    val tagAlsoReplaceTrackArtistToggle: String
        get() = when (language) {
            AppLanguage.RU -> "Также заменить исполнителя у каждого трека"
            AppLanguage.EN -> "Also replace artist on every track"
            AppLanguage.ZH_TW -> "同時替換每首曲目的演出者"
            AppLanguage.JA -> "各トラックのアーティスト名も置き換える"
            AppLanguage.DE -> "Auch Künstler bei jedem Titel ersetzen"
            AppLanguage.ES -> "Reemplazar también el artista en cada pista"
            AppLanguage.FR -> "Remplacer aussi l'artiste de chaque piste"
            AppLanguage.ID -> "Juga ganti artis di setiap trek"
            AppLanguage.IT -> "Sostituisci anche l'artista di ogni brano"
            AppLanguage.PL -> "Zastąp również wykonawcę każdego utworu"
            AppLanguage.PT -> "Substituir também o artista de cada faixa"
            AppLanguage.KO -> "모든 트랙의 아티스트도 함께 변경"
        }

    val tagAlsoReplaceTrackArtistWarning: String
        get() = when (language) {
            AppLanguage.RU -> "Исполнители отдельных треков (feat.) будут перезаписаны"
            AppLanguage.EN -> "Individual track artists (feat.) will be overwritten"
            AppLanguage.ZH_TW -> "單曲的個別客串演出者（feat.）將會被覆寫"
            AppLanguage.JA -> "個別の参加アーティスト（feat.）も上書きされます"
            AppLanguage.DE -> "Einzelne Titel-Künstler (feat.) werden überschrieben"
            AppLanguage.ES -> "Los artistas individuales de cada pista (feat.) se sobrescribirán"
            AppLanguage.FR -> "Les artistes individuels des pistes (feat.) seront écrasés"
            AppLanguage.ID -> "Artis individu pada trek (feat.) akan ditimpa"
            AppLanguage.IT -> "Gli artisti dei singoli brani (feat.) verranno sovrascritti"
            AppLanguage.PL -> "Wykonawcy poszczególnych utworów (feat.) zostaną nadpisani"
            AppLanguage.PT -> "Os artistas individuais das faixas (feat.) serão sobrescritos"
            AppLanguage.KO -> "개별 트랙의 피처링(feat.) 아티스트 정보가 덮어쓰기됩니다"
        }

    fun tagWillModifyFilesSummary(count: Int): String = when (language) {
        AppLanguage.RU -> "Будет изменено ${formatFiles(count)}"
        AppLanguage.EN -> "Will modify ${formatFiles(count)}"
        AppLanguage.ZH_TW -> "將修改 ${formatFiles(count)}"
        AppLanguage.JA -> "${formatFiles(count)}を変更します"
        AppLanguage.DE -> "${formatFiles(count)} werden geändert"
        AppLanguage.ES -> "Se modificarán ${formatFiles(count)}"
        AppLanguage.FR -> "${formatFiles(count)} seront modifiés"
        AppLanguage.ID -> "Akan mengubah ${formatFiles(count)}"
        AppLanguage.IT -> "Verranno modificati ${formatFiles(count)}"
        AppLanguage.PL -> "Zostanie zmienionych: ${formatFiles(count)}"
        AppLanguage.PT -> "Serão modificados ${formatFiles(count)}"
        AppLanguage.KO -> "${formatFiles(count)} 수정 예정"
    }

    val tagClearSelectionAction: String
        get() = when (language) {
            AppLanguage.RU -> "Снять выбор"
            AppLanguage.EN -> "Clear selection"
            AppLanguage.ZH_TW -> "取消選取"
            AppLanguage.JA -> "選択を解除"
            AppLanguage.DE -> "Auswahl aufheben"
            AppLanguage.ES -> "Limpiar selección"
            AppLanguage.FR -> "Effacer la sélection"
            AppLanguage.ID -> "Hapus pilihan"
            AppLanguage.IT -> "Deseleziona"
            AppLanguage.PL -> "Odznacz"
            AppLanguage.PT -> "Limpar seleção"
            AppLanguage.KO -> "선택 해제"
        }

    val tagHeaderEditButton: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить"
            AppLanguage.EN -> "Edit"
            AppLanguage.ZH_TW -> "修改"
            AppLanguage.JA -> "編集"
            AppLanguage.DE -> "Ändern"
            AppLanguage.ES -> "Editar"
            AppLanguage.FR -> "Modifier"
            AppLanguage.ID -> "Ubah"
            AppLanguage.IT -> "Modifica"
            AppLanguage.PL -> "Zmień"
            AppLanguage.PT -> "Editar"
            AppLanguage.KO -> "변경"
        }

    fun tagBatchProgressMessage(completed: Int, total: Int): String = when (language) {
        AppLanguage.RU -> "Запись: $completed из $total…"
        AppLanguage.EN -> "Writing: $completed of $total…"
        AppLanguage.ZH_TW -> "寫入中：$completed / $total…"
        AppLanguage.JA -> "書き込み中: $completed / $total…"
        AppLanguage.DE -> "Schreibe: $completed von $total…"
        AppLanguage.ES -> "Escribiendo: $completed de $total…"
        AppLanguage.FR -> "Écriture : $completed sur $total…"
        AppLanguage.ID -> "Menulis: $completed dari $total…"
        AppLanguage.IT -> "Scrittura: $completed di $total…"
        AppLanguage.PL -> "Zapisywanie: $completed z $total…"
        AppLanguage.PT -> "Gravando: $completed de $total…"
        AppLanguage.KO -> "기록 중: $completed / $total…"
    }

    fun tagBatchErrorsHeader(count: Int): String = when (language) {
        AppLanguage.RU -> "Ошибки записи ($count)"
        AppLanguage.EN -> "Write errors ($count)"
        AppLanguage.ZH_TW -> "寫入錯誤 ($count)"
        AppLanguage.JA -> "書き込みエラー ($count)"
        AppLanguage.DE -> "Schreibfehler ($count)"
        AppLanguage.ES -> "Errores de escritura ($count)"
        AppLanguage.FR -> "Erreurs d'écriture ($count)"
        AppLanguage.ID -> "Kesalahan penulisan ($count)"
        AppLanguage.IT -> "Errori di scrittura ($count)"
        AppLanguage.PL -> "Błędy zapisu ($count)"
        AppLanguage.PT -> "Erros de gravação ($count)"
        AppLanguage.KO -> "쓰기 오류 ($count)"
    }

    fun tagDiscChipLabel(disc: String): String = when (language) {
        AppLanguage.RU -> "Диск $disc"
        AppLanguage.EN -> "Disc $disc"
        AppLanguage.ZH_TW -> "碟 $disc"
        AppLanguage.JA -> "Disc $disc"
        AppLanguage.DE -> "CD $disc"
        AppLanguage.ES -> "Disco $disc"
        AppLanguage.FR -> "Disque $disc"
        AppLanguage.ID -> "Disk $disc"
        AppLanguage.IT -> "Disco $disc"
        AppLanguage.PL -> "Płyta $disc"
        AppLanguage.PT -> "Disco $disc"
        AppLanguage.KO -> "디스크 $disc"
    }

    val onlineLookupSheetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Подобрать из интернета"
            AppLanguage.EN -> "Fetch from Internet"
            AppLanguage.ZH_TW -> "從網路自動配對"
            AppLanguage.JA -> "インターネットから取得"
            AppLanguage.DE -> "Aus dem Internet abrufen"
            AppLanguage.ES -> "Buscar en Internet"
            AppLanguage.FR -> "Rechercher sur Internet"
            AppLanguage.ID -> "Cari dari Internet"
            AppLanguage.IT -> "Cerca su Internet"
            AppLanguage.PL -> "Pobierz z internetu"
            AppLanguage.PT -> "Buscar na Internet"
            AppLanguage.KO -> "인터넷에서 메타데이터 찾기"
        }

    val onlineLookupSearchingLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Поиск в открытых источниках…"
            AppLanguage.EN -> "Searching open metadata sources…"
            AppLanguage.ZH_TW -> "正在搜尋開放資料庫…"
            AppLanguage.JA -> "オンラインデータベースを検索中…"
            AppLanguage.DE -> "Suche in offenen Datenbanken…"
            AppLanguage.ES -> "Buscando en fuentes abiertas…"
            AppLanguage.FR -> "Recherche dans les bases ouvertes…"
            AppLanguage.ID -> "Mencari di sumber terbuka…"
            AppLanguage.IT -> "Ricerca nelle fonti aperte…"
            AppLanguage.PL -> "Wyszukiwanie w otwartych źródłach…"
            AppLanguage.PT -> "Buscando em fontes abertas…"
            AppLanguage.KO -> "오픈 데이터베이스 검색 중…"
        }

    val onlineLookupRetryButton: String
        get() = when (language) {
            AppLanguage.RU -> "Повторить"
            AppLanguage.EN -> "Retry"
            AppLanguage.ZH_TW -> "重試"
            AppLanguage.JA -> "再試行"
            AppLanguage.DE -> "Wiederholen"
            AppLanguage.ES -> "Reintentar"
            AppLanguage.FR -> "Réessayer"
            AppLanguage.ID -> "Coba lagi"
            AppLanguage.IT -> "Riprova"
            AppLanguage.PL -> "Ponów"
            AppLanguage.PT -> "Tentar novamente"
            AppLanguage.KO -> "다시 시도"
        }

    val onlineLookupNoNetworkMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Нет подключения к интернету. Проверьте сеть и попробуйте снова."
            AppLanguage.EN -> "No internet connection. Check your network and try again."
            AppLanguage.ZH_TW -> "無網路連線。請檢查網路後重試。"
            AppLanguage.JA -> "インターネット接続がありません。通信環境を確認して再試行してください。"
            AppLanguage.DE -> "Keine Internetverbindung. Bitte Netzwerk prüfen und erneut versuchen."
            AppLanguage.ES -> "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo."
            AppLanguage.FR -> "Aucune connexion Internet. Vérifiez votre réseau et réessayez."
            AppLanguage.ID -> "Tidak ada koneksi internet. Periksa jaringan Anda lalu coba lagi."
            AppLanguage.IT -> "Nessuna connessione Internet. Controlla la rete e riprova."
            AppLanguage.PL -> "Brak połączenia z internetem. Sprawdź sieć i spróbuj ponownie."
            AppLanguage.PT -> "Sem conexão com a internet. Verifique sua rede e tente novamente."
            AppLanguage.KO -> "인터넷에 연결되어 있지 않습니다. 네트워크를 확인한 후 다시 시도하세요."
        }

    val onlineLookupDisabledInSettingsMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Подбор метаданных из интернета выключен в настройках."
            AppLanguage.EN -> "Online metadata lookup is disabled in Settings."
            AppLanguage.ZH_TW -> "已在設定中停用網路中繼資料配對。"
            AppLanguage.JA -> "設定で「インターネットからのメタデータ取得」がオフになっています。"
            AppLanguage.DE -> "Online-Metadatensuche ist in den Einstellungen deaktiviert."
            AppLanguage.ES -> "La búsqueda de metadatos en línea está desactivada en Ajustes."
            AppLanguage.FR -> "La recherche de métadonnées en ligne est désactivée dans les paramètres."
            AppLanguage.ID -> "Pencarian metadata online dinonaktifkan di Pengaturan."
            AppLanguage.IT -> "La ricerca online dei metadati è disattivata nelle Impostazioni."
            AppLanguage.PL -> "Pobieranie metadanych z internetu jest wyłączone w ustawieniach."
            AppLanguage.PT -> "A busca de metadados online está desativada nas Configurações."
            AppLanguage.KO -> "설정에서 인터넷 메타데이터 찾기가 꺼져 있습니다."
        }

    val onlineLookupNoResultsMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Подходящие варианты не найдены. Попробуйте уточнить запрос."
            AppLanguage.EN -> "No matching releases found. Try refining the search query."
            AppLanguage.ZH_TW -> "找不到符合的結果，請嘗試調整關鍵字。"
            AppLanguage.JA -> "一致する候補が見つかりませんでした。検索語句を調整してください。"
            AppLanguage.DE -> "Keine passenden Treffer gefunden. Versuche die Suchanfrage anzupassen."
            AppLanguage.ES -> "No se encontraron resultados. Intenta ajustar la búsqueda."
            AppLanguage.FR -> "Aucun résultat correspondant. Essayez d'affiner la recherche."
            AppLanguage.ID -> "Tidak ada hasil yang cocok. Coba ubah kata kunci pencarian."
            AppLanguage.IT -> "Nessun risultato trovato. Prova a modificare la ricerca."
            AppLanguage.PL -> "Nie znaleziono pasujących wyników. Spróbuj zmienić zapytanie."
            AppLanguage.PT -> "Nenhum resultado encontrado. Tente refinar a pesquisa."
            AppLanguage.KO -> "일치하는 결과를 찾지 못했습니다. 검색어를 수정해 보세요."
        }

    val onlineMatchHighBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Высокое"
            AppLanguage.EN -> "High"
            AppLanguage.ZH_TW -> "高吻合度"
            AppLanguage.JA -> "一致度: 高"
            AppLanguage.DE -> "Hoch"
            AppLanguage.ES -> "Alta"
            AppLanguage.FR -> "Élevée"
            AppLanguage.ID -> "Tinggi"
            AppLanguage.IT -> "Alta"
            AppLanguage.PL -> "Wysokie"
            AppLanguage.PT -> "Alta"
            AppLanguage.KO -> "높음"
        }

    val onlineMatchMediumBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Среднее"
            AppLanguage.EN -> "Medium"
            AppLanguage.ZH_TW -> "中吻合度"
            AppLanguage.JA -> "一致度: 中"
            AppLanguage.DE -> "Mittel"
            AppLanguage.ES -> "Media"
            AppLanguage.FR -> "Moyenne"
            AppLanguage.ID -> "Sedang"
            AppLanguage.IT -> "Media"
            AppLanguage.PL -> "Średnie"
            AppLanguage.PT -> "Média"
            AppLanguage.KO -> "보통"
        }

    val onlineMatchLowBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Низкое"
            AppLanguage.EN -> "Low"
            AppLanguage.ZH_TW -> "低吻合度"
            AppLanguage.JA -> "一致度: 低"
            AppLanguage.DE -> "Niedrig"
            AppLanguage.ES -> "Baja"
            AppLanguage.FR -> "Faible"
            AppLanguage.ID -> "Rendah"
            AppLanguage.IT -> "Bassa"
            AppLanguage.PL -> "Niskie"
            AppLanguage.PT -> "Baixa"
            AppLanguage.KO -> "낮음"
        }

    val onlineSourceStatusLoading: String
        get() = when (language) {
            AppLanguage.RU -> "поиск…"
            AppLanguage.EN -> "searching…"
            AppLanguage.ZH_TW -> "搜尋中…"
            AppLanguage.JA -> "検索中…"
            AppLanguage.DE -> "suche…"
            AppLanguage.ES -> "buscando…"
            AppLanguage.FR -> "recherche…"
            AppLanguage.ID -> "mencari…"
            AppLanguage.IT -> "ricerca…"
            AppLanguage.PL -> "szukanie…"
            AppLanguage.PT -> "buscando…"
            AppLanguage.KO -> "검색 중…"
        }

    val onlineSourceStatusEmpty: String
        get() = when (language) {
            AppLanguage.RU -> "0"
            AppLanguage.EN -> "0"
            AppLanguage.ZH_TW -> "0"
            AppLanguage.JA -> "0"
            AppLanguage.DE -> "0"
            AppLanguage.ES -> "0"
            AppLanguage.FR -> "0"
            AppLanguage.ID -> "0"
            AppLanguage.IT -> "0"
            AppLanguage.PL -> "0"
            AppLanguage.PT -> "0"
            AppLanguage.KO -> "0"
        }

    val onlineSourceStatusError: String
        get() = when (language) {
            AppLanguage.RU -> "ошибка"
            AppLanguage.EN -> "error"
            AppLanguage.ZH_TW -> "錯誤"
            AppLanguage.JA -> "エラー"
            AppLanguage.DE -> "Fehler"
            AppLanguage.ES -> "error"
            AppLanguage.FR -> "erreur"
            AppLanguage.ID -> "galat"
            AppLanguage.IT -> "errore"
            AppLanguage.PL -> "błąd"
            AppLanguage.PT -> "erro"
            AppLanguage.KO -> "오류"
        }

    val onlineFieldTableHeaderField: String
        get() = when (language) {
            AppLanguage.RU -> "Поле"
            AppLanguage.EN -> "Field"
            AppLanguage.ZH_TW -> "欄位"
            AppLanguage.JA -> "項目"
            AppLanguage.DE -> "Feld"
            AppLanguage.ES -> "Campo"
            AppLanguage.FR -> "Champ"
            AppLanguage.ID -> "Kolom"
            AppLanguage.IT -> "Campo"
            AppLanguage.PL -> "Pole"
            AppLanguage.PT -> "Campo"
            AppLanguage.KO -> "항목"
        }

    val onlineFieldTableHeaderCurrent: String
        get() = when (language) {
            AppLanguage.RU -> "Сейчас"
            AppLanguage.EN -> "Current"
            AppLanguage.ZH_TW -> "目前值"
            AppLanguage.JA -> "現在"
            AppLanguage.DE -> "Aktuell"
            AppLanguage.ES -> "Actual"
            AppLanguage.FR -> "Actuel"
            AppLanguage.ID -> "Saat ini"
            AppLanguage.IT -> "Attuale"
            AppLanguage.PL -> "Obecnie"
            AppLanguage.PT -> "Atual"
            AppLanguage.KO -> "현재 값"
        }

    val onlineFieldTableHeaderSuggested: String
        get() = when (language) {
            AppLanguage.RU -> "Предложено"
            AppLanguage.EN -> "Suggested"
            AppLanguage.ZH_TW -> "建議值"
            AppLanguage.JA -> "候補"
            AppLanguage.DE -> "Vorschlag"
            AppLanguage.ES -> "Sugerido"
            AppLanguage.FR -> "Suggéré"
            AppLanguage.ID -> "Disarankan"
            AppLanguage.IT -> "Suggerito"
            AppLanguage.PL -> "Proponowane"
            AppLanguage.PT -> "Sugerido"
            AppLanguage.KO -> "추천 값"
        }

    val onlineReplaceAllAction: String
        get() = when (language) {
            AppLanguage.RU -> "Заменить всё"
            AppLanguage.EN -> "Replace all"
            AppLanguage.ZH_TW -> "全部取代"
            AppLanguage.JA -> "すべて置換"
            AppLanguage.DE -> "Alle ersetzen"
            AppLanguage.ES -> "Reemplazar todo"
            AppLanguage.FR -> "Tout remplacer"
            AppLanguage.ID -> "Ganti semua"
            AppLanguage.IT -> "Sostituisci tutto"
            AppLanguage.PL -> "Zastąp wszystko"
            AppLanguage.PT -> "Substituir tudo"
            AppLanguage.KO -> "모두 덮어쓰기"
        }

    val onlineOnlyEmptyAction: String
        get() = when (language) {
            AppLanguage.RU -> "Только пустые"
            AppLanguage.EN -> "Only empty"
            AppLanguage.ZH_TW -> "僅空白欄位"
            AppLanguage.JA -> "未入力のみ"
            AppLanguage.DE -> "Nur leere"
            AppLanguage.ES -> "Solo vacíos"
            AppLanguage.FR -> "Champs vides uniquement"
            AppLanguage.ID -> "Hanya yang kosong"
            AppLanguage.IT -> "Solo vuoti"
            AppLanguage.PL -> "Tylko puste"
            AppLanguage.PT -> "Apenas vazios"
            AppLanguage.KO -> "빈 항목만"
        }

    val onlineApplySelectedAction: String
        get() = when (language) {
            AppLanguage.RU -> "Применить выбранное"
            AppLanguage.EN -> "Apply selected"
            AppLanguage.ZH_TW -> "套用所選"
            AppLanguage.JA -> "選択項目を適用"
            AppLanguage.DE -> "Auswahl übernehmen"
            AppLanguage.ES -> "Aplicar selección"
            AppLanguage.FR -> "Appliquer la sélection"
            AppLanguage.ID -> "Terapkan pilihan"
            AppLanguage.IT -> "Applica selezione"
            AppLanguage.PL -> "Zastosuj wybrane"
            AppLanguage.PT -> "Aplicar selecionados"
            AppLanguage.KO -> "선택 항목 적용"
        }

    val onlineCoversSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Варианты обложек (≥ 300×300)"
            AppLanguage.EN -> "Cover Art Options (≥ 300×300)"
            AppLanguage.ZH_TW -> "封面選項 (≥ 300×300)"
            AppLanguage.JA -> "カバーアート候補 (≥ 300×300)"
            AppLanguage.DE -> "Cover-Optionen (≥ 300×300)"
            AppLanguage.ES -> "Opciones de portada (≥ 300×300)"
            AppLanguage.FR -> "Options de pochette (≥ 300×300)"
            AppLanguage.ID -> "Pilihan Sampul (≥ 300×300)"
            AppLanguage.IT -> "Opzioni copertina (≥ 300×300)"
            AppLanguage.PL -> "Warianty okładek (≥ 300×300)"
            AppLanguage.PT -> "Opções de capa (≥ 300×300)"
            AppLanguage.KO -> "커버 아트 후보 (≥ 300×300)"
        }

    val onlineCoverBestBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Лучшее"
            AppLanguage.EN -> "Best"
            AppLanguage.ZH_TW -> "最佳"
            AppLanguage.JA -> "最高画質"
            AppLanguage.DE -> "Beste"
            AppLanguage.ES -> "Mejor"
            AppLanguage.FR -> "Meilleure"
            AppLanguage.ID -> "Terbaik"
            AppLanguage.IT -> "Migliore"
            AppLanguage.PL -> "Najlepsza"
            AppLanguage.PT -> "Melhor"
            AppLanguage.KO -> "최고 화질"
        }

    val onlineCoverDownloadingLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Загрузка и проверка обложки…"
            AppLanguage.EN -> "Downloading & verifying cover…"
            AppLanguage.ZH_TW -> "正在下載並驗證封面尺寸…"
            AppLanguage.JA -> "カバーをダウンロード・検証中…"
            AppLanguage.DE -> "Cover wird geladen und geprüft…"
            AppLanguage.ES -> "Descargando y verificando portada…"
            AppLanguage.FR -> "Téléchargement et vérification…"
            AppLanguage.ID -> "Mengunduh & memeriksa sampul…"
            AppLanguage.IT -> "Download e verifica copertina…"
            AppLanguage.PL -> "Pobieranie i weryfikacja okładki…"
            AppLanguage.PT -> "Baixando e verificando capa…"
            AppLanguage.KO -> "커버 다운로드 및 해상도 확인 중…"
        }

    val onlineCoverTooSmallRejectedToast: String
        get() = when (language) {
            AppLanguage.RU -> "Обложка меньше 300×300 пикселей и была отклонена"
            AppLanguage.EN -> "Cover is smaller than 300×300 px and was rejected"
            AppLanguage.ZH_TW -> "封面小於 300×300 像素，已略過"
            AppLanguage.JA -> "カバー画像が 300×300 px 未満のため除外されました"
            AppLanguage.DE -> "Cover ist kleiner als 300×300 px und wurde abgelehnt"
            AppLanguage.ES -> "La portada es menor de 300×300 px y fue descartada"
            AppLanguage.FR -> "La pochette fait moins de 300×300 px et a été ignorée"
            AppLanguage.ID -> "Sampul lebih kecil dari 300×300 px dan ditolak"
            AppLanguage.IT -> "La copertina è inferiore a 300×300 px ed è stata scartata"
            AppLanguage.PL -> "Okładka jest mniejsza niż 300×300 px i została odrzucona"
            AppLanguage.PT -> "A capa é menor que 300×300 px e foi rejeitada"
            AppLanguage.KO -> "커버 해상도가 300×300 px 미만이어서 제외되었습니다"
        }

    fun onlineSmartQuickMatchBanner(title: String, artist: String, source: String): String = when (language) {
        AppLanguage.RU -> "Найдено: $title — $artist ($source). Применить?"
        AppLanguage.EN -> "Found: $title — $artist ($source). Apply?"
        AppLanguage.ZH_TW -> "已找到：$title — $artist ($source)。要套用嗎？"
        AppLanguage.JA -> "候補発見: $title — $artist ($source)。適用しますか？"
        AppLanguage.DE -> "Gefunden: $title — $artist ($source). Übernehmen?"
        AppLanguage.ES -> "Encontrado: $title — $artist ($source). ¿Aplicar?"
        AppLanguage.FR -> "Trouvé : $title — $artist ($source). Appliquer ?"
        AppLanguage.ID -> "Ditemukan: $title — $artist ($source). Terapkan?"
        AppLanguage.IT -> "Trovato: $title — $artist ($source). Applicare?"
        AppLanguage.PL -> "Znaleziono: $title — $artist ($source). Zastosować?"
        AppLanguage.PT -> "Encontrado: $title — $artist ($source). Aplicar?"
        AppLanguage.KO -> "찾음: $title — $artist ($source). 적용하시겠습니까?"
    }

    val onlineSmartApplyButton: String
        get() = when (language) {
            AppLanguage.RU -> "Применить"
            AppLanguage.EN -> "Apply"
            AppLanguage.ZH_TW -> "套用"
            AppLanguage.JA -> "適用"
            AppLanguage.DE -> "Übernehmen"
            AppLanguage.ES -> "Aplicar"
            AppLanguage.FR -> "Appliquer"
            AppLanguage.ID -> "Terapkan"
            AppLanguage.IT -> "Applica"
            AppLanguage.PL -> "Zastosuj"
            AppLanguage.PT -> "Aplicar"
            AppLanguage.KO -> "적용"
        }

    val onlineFillTracksFromReleaseToggle: String
        get() = when (language) {
            AppLanguage.RU -> "Заполнить треки по релизу"
            AppLanguage.EN -> "Fill tracks from release"
            AppLanguage.ZH_TW -> "依發行版本填入各曲目資訊"
            AppLanguage.JA -> "リリース情報から各トラックを補完"
            AppLanguage.DE -> "Titel anhand der Veröffentlichung ausfüllen"
            AppLanguage.ES -> "Rellenar pistas según el lanzamiento"
            AppLanguage.FR -> "Remplir les pistes depuis la sortie"
            AppLanguage.ID -> "Isi trek berdasarkan rilis"
            AppLanguage.IT -> "Compila brani dalla pubblicazione"
            AppLanguage.PL -> "Uzupełnij utwory według wydania"
            AppLanguage.PT -> "Preencher faixas pelo lançamento"
            AppLanguage.KO -> "릴리스 정보로 트랙 채우기"
        }

    val onlineFillTracksPreviewHeader: String
        get() = when (language) {
            AppLanguage.RU -> "Предпросмотр изменений по трекам релиза"
            AppLanguage.EN -> "Preview of per-track release changes"
            AppLanguage.ZH_TW -> "各曲目變更預覽"
            AppLanguage.JA -> "トラックごとの変更プレビュー"
            AppLanguage.DE -> "Vorschau der Titeländerungen"
            AppLanguage.ES -> "Vista previa de cambios por pista"
            AppLanguage.FR -> "Aperçu des modifications par piste"
            AppLanguage.ID -> "Pratinjau perubahan per trek"
            AppLanguage.IT -> "Anteprima modifiche per brano"
            AppLanguage.PL -> "Podgląd zmian dla poszczególnych utworów"
            AppLanguage.PT -> "Prévia das alterações por faixa"
            AppLanguage.KO -> "트랙별 변경 사항 미리보기"
        }

    val onlineConsentDialogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Подбор метаданных из интернета"
            AppLanguage.EN -> "Online Metadata Lookup"
            AppLanguage.ZH_TW -> "從網路配對中繼資料"
            AppLanguage.JA -> "インターネットからのメタデータ取得"
            AppLanguage.DE -> "Metadaten aus dem Internet abrufen"
            AppLanguage.ES -> "Búsqueda de metadatos en Internet"
            AppLanguage.FR -> "Recherche de métadonnées sur Internet"
            AppLanguage.ID -> "Pencarian Metadata dari Internet"
            AppLanguage.IT -> "Ricerca metadati su Internet"
            AppLanguage.PL -> "Pobieranie metadanych z internetu"
            AppLanguage.PT -> "Busca de metadados na Internet"
            AppLanguage.KO -> "인터넷에서 메타데이터 찾기"
        }

    val onlineConsentDialogMessage: String
        get() = when (language) {
            AppLanguage.RU -> "Для подбора будут отправлены название трека, исполнитель и альбом на серверы MusicBrainz, Cover Art Archive, iTunes и Deezer. Файлы и тексты не отправляются."
            AppLanguage.EN -> "To find matches, the track title, artist, and album will be sent to MusicBrainz, Cover Art Archive, iTunes, and Deezer servers. Audio files and lyrics are never sent."
            AppLanguage.ZH_TW -> "為了配對資料，系統會將曲目名稱、演出者與專輯名稱傳送至 MusicBrainz、Cover Art Archive、iTunes 與 Deezer 伺服器。音訊檔案與歌詞絕不會上傳。"
            AppLanguage.JA -> "候補を検索するため、曲名・アーティスト名・アルバム名が MusicBrainz、Cover Art Archive、iTunes、Deezer のサーバーに送信されます。音声ファイルや歌詞は送信されません。"
            AppLanguage.DE -> "Für die Suche werden Titel, Künstler und Album an die Server von MusicBrainz, Cover Art Archive, iTunes und Deezer gesendet. Audiodateien und Liedtexte werden nicht übertragen."
            AppLanguage.ES -> "Para buscar coincidencias, se enviarán el título, el artista y el álbum a los servidores de MusicBrainz, Cover Art Archive, iTunes y Deezer. Los archivos de audio y letras no se envían."
            AppLanguage.FR -> "Pour trouver des correspondances, le titre, l'artiste et l'album seront envoyés aux serveurs MusicBrainz, Cover Art Archive, iTunes et Deezer. Les fichiers audio et paroles ne sont jamais envoyés."
            AppLanguage.ID -> "Untuk mencari kecocokan, judul lagu, artis, dan album akan dikirim ke server MusicBrainz, Cover Art Archive, iTunes, dan Deezer. File audio dan lirik tidak pernah dikirim."
            AppLanguage.IT -> "Per trovare corrispondenze, titolo, artista e album verranno inviati ai server di MusicBrainz, Cover Art Archive, iTunes e Deezer. I file audio e i testi non vengono mai inviati."
            AppLanguage.PL -> "W celu dopasowania tytuł utworu, wykonawca i album zostaną wysłane do serwerów MusicBrainz, Cover Art Archive, iTunes oraz Deezer. Pliki audio i teksty nie są wysyłane."
            AppLanguage.PT -> "Para encontrar correspondências, o título da faixa, artista e álbum serão enviados aos servidores MusicBrainz, Cover Art Archive, iTunes e Deezer. Arquivos de áudio e letras nunca são enviados."
            AppLanguage.KO -> "정보를 찾기 위해 곡 제목, 아티스트, 앨범 이름이 MusicBrainz, Cover Art Archive, iTunes 및 Deezer 서버로 전송됩니다. 오디오 파일과 가사는 전송되지 않습니다."
        }

    val onlineConsentAllowAction: String
        get() = when (language) {
            AppLanguage.RU -> "Разрешить"
            AppLanguage.EN -> "Allow"
            AppLanguage.ZH_TW -> "允許"
            AppLanguage.JA -> "許可する"
            AppLanguage.DE -> "Erlauben"
            AppLanguage.ES -> "Permitir"
            AppLanguage.FR -> "Autoriser"
            AppLanguage.ID -> "Izinkan"
            AppLanguage.IT -> "Consenti"
            AppLanguage.PL -> "Zezwól"
            AppLanguage.PT -> "Permitir"
            AppLanguage.KO -> "허용"
        }

    val onlineConsentNotNowAction: String
        get() = when (language) {
            AppLanguage.RU -> "Не сейчас"
            AppLanguage.EN -> "Not now"
            AppLanguage.ZH_TW -> "稍後再說"
            AppLanguage.JA -> "今はしない"
            AppLanguage.DE -> "Nicht jetzt"
            AppLanguage.ES -> "Ahora no"
            AppLanguage.FR -> "Pas maintenant"
            AppLanguage.ID -> "Jangan sekarang"
            AppLanguage.IT -> "Non ora"
            AppLanguage.PL -> "Nie teraz"
            AppLanguage.PT -> "Agora não"
            AppLanguage.KO -> "나중에"
        }

    val settingsOnlineMetadataTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Подбор метаданных из интернета"
            AppLanguage.EN -> "Online metadata lookup"
            AppLanguage.ZH_TW -> "從網路配對中繼資料"
            AppLanguage.JA -> "インターネットからのメタデータ取得"
            AppLanguage.DE -> "Metadaten aus dem Internet abrufen"
            AppLanguage.ES -> "Búsqueda de metadatos en Internet"
            AppLanguage.FR -> "Recherche de métadonnées sur Internet"
            AppLanguage.ID -> "Pencarian metadata dari internet"
            AppLanguage.IT -> "Ricerca metadati su Internet"
            AppLanguage.PL -> "Pobieranie metadanych z internetu"
            AppLanguage.PT -> "Busca de metadados na Internet"
            AppLanguage.KO -> "인터넷에서 메타데이터 찾기"
        }

    val settingsOnlineMetadataSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Поиск тегов и обложек (≥ 300×300) в открытых каталогах MusicBrainz, Cover Art Archive, iTunes и Deezer"
            AppLanguage.EN -> "Search tags and cover art (≥ 300×300) in MusicBrainz, Cover Art Archive, iTunes, and Deezer"
            AppLanguage.ZH_TW -> "於 MusicBrainz、Cover Art Archive、iTunes 與 Deezer 搜尋標籤與高解析封面 (≥ 300×300)"
            AppLanguage.JA -> "MusicBrainz、Cover Art Archive、iTunes、Deezer からタグとカバー画像 (≥ 300×300) を検索"
            AppLanguage.DE -> "Tags und Cover (≥ 300×300) bei MusicBrainz, Cover Art Archive, iTunes und Deezer suchen"
            AppLanguage.ES -> "Buscar etiquetas y portadas (≥ 300×300) en MusicBrainz, Cover Art Archive, iTunes y Deezer"
            AppLanguage.FR -> "Rechercher des tags et pochettes (≥ 300×300) sur MusicBrainz, Cover Art Archive, iTunes et Deezer"
            AppLanguage.ID -> "Cari tag dan sampul (≥ 300×300) di MusicBrainz, Cover Art Archive, iTunes, dan Deezer"
            AppLanguage.IT -> "Cerca tag e copertine (≥ 300×300) su MusicBrainz, Cover Art Archive, iTunes e Deezer"
            AppLanguage.PL -> "Wyszukuj tagi i okładki (≥ 300×300) w MusicBrainz, Cover Art Archive, iTunes i Deezer"
            AppLanguage.PT -> "Buscar tags e capas (≥ 300×300) no MusicBrainz, Cover Art Archive, iTunes e Deezer"
            AppLanguage.KO -> "MusicBrainz, Cover Art Archive, iTunes, Deezer에서 태그 및 커버(≥ 300×300) 검색"
        }

    val settingsDataSourcesItemTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Источники данных"
            AppLanguage.EN -> "Data sources"
            AppLanguage.ZH_TW -> "資料來源與授權條款"
            AppLanguage.JA -> "データ提供元・利用規約"
            AppLanguage.DE -> "Datenquellen"
            AppLanguage.ES -> "Fuentes de datos"
            AppLanguage.FR -> "Sources de données"
            AppLanguage.ID -> "Sumber data"
            AppLanguage.IT -> "Fonti dei dati"
            AppLanguage.PL -> "Źródła danych"
            AppLanguage.PT -> "Fontes de dados"
            AppLanguage.KO -> "데이터 출처 및 약관"
        }

    val settingsDataSourcesAttributionNote: String
        get() = when (language) {
            AppLanguage.RU -> "Метаданные и обложки предоставляются открытыми каталогами MusicBrainz (CC0 / открытая лицензия MetaBrainz Foundation) и Cover Art Archive (совместный проект Internet Archive и MusicBrainz), а также публичными каталогами iTunes Search API и Deezer API."
            AppLanguage.EN -> "Metadata and cover artwork are provided by MusicBrainz (CC0 / MetaBrainz Foundation) and Cover Art Archive (a joint project between the Internet Archive and MusicBrainz), as well as public iTunes Search API and Deezer API catalogs."
            AppLanguage.ZH_TW -> "中繼資料與封面由 MusicBrainz (CC0 / MetaBrainz 基金會) 與 Cover Art Archive (Internet Archive 與 MusicBrainz 合作專案)，以及公開的 iTunes Search API 與 Deezer API 提供。"
            AppLanguage.JA -> "メタデータおよびカバーアートは、MusicBrainz (CC0 / MetaBrainz Foundation) と Cover Art Archive (Internet Archive と MusicBrainz の共同プロジェクト)、および公開されている iTunes Search API / Deezer API により提供されています。"
            AppLanguage.DE -> "Metadaten und Cover stammen von MusicBrainz (CC0 / MetaBrainz Foundation) und dem Cover Art Archive (Gemeinschaftsprojekt von Internet Archive und MusicBrainz) sowie den öffentlichen APIs von iTunes und Deezer."
            AppLanguage.ES -> "Los metadatos y portadas son proporcionados por MusicBrainz (CC0 / MetaBrainz Foundation) y Cover Art Archive (proyecto conjunto de Internet Archive y MusicBrainz), así como por las API públicas de iTunes y Deezer."
            AppLanguage.FR -> "Les métadonnées et pochettes sont fournies par MusicBrainz (CC0 / MetaBrainz Foundation) et Cover Art Archive (projet conjoint d'Internet Archive et MusicBrainz), ainsi que par les API publiques iTunes et Deezer."
            AppLanguage.ID -> "Metadata dan sampul disediakan oleh MusicBrainz (CC0 / MetaBrainz Foundation) dan Cover Art Archive (proyek bersama Internet Archive dan MusicBrainz), serta API publik iTunes dan Deezer."
            AppLanguage.IT -> "Metadati e copertine sono forniti da MusicBrainz (CC0 / MetaBrainz Foundation) e Cover Art Archive (progetto congiunto di Internet Archive e MusicBrainz), oltre alle API pubbliche di iTunes e Deezer."
            AppLanguage.PL -> "Metadane i okładki są dostarczane przez MusicBrainz (CC0 / MetaBrainz Foundation) oraz Cover Art Archive (wspólny projekt Internet Archive i MusicBrainz), a także publiczne API iTunes i Deezer."
            AppLanguage.PT -> "Os metadados e capas são fornecidos pelo MusicBrainz (CC0 / MetaBrainz Foundation) e Cover Art Archive (projeto conjunto do Internet Archive e MusicBrainz), além das APIs públicas do iTunes e Deezer."
            AppLanguage.KO -> "메타데이터와 커버 아트는 MusicBrainz (CC0 / MetaBrainz 재단), Cover Art Archive (Internet Archive 및 MusicBrainz 공동 프로젝트), 그리고 공개 iTunes Search API 및 Deezer API에서 제공됩니다."
        }

    val catProfileAndFriends: String
        get() = when (language) {
            AppLanguage.RU -> "Профиль и друзья"
            AppLanguage.EN -> "Profile & Friends"
            AppLanguage.ZH_TW -> "個人檔案與好友"
            AppLanguage.JA -> "プロフィールとフレンド"
            AppLanguage.DE -> "Profil & Freunde"
            AppLanguage.ES -> "Perfil y amigos"
            AppLanguage.FR -> "Profil et amis"
            AppLanguage.ID -> "Profil & Teman"
            AppLanguage.IT -> "Profilo e amici"
            AppLanguage.PL -> "Profil i znajomi"
            AppLanguage.PT -> "Perfil e amigos"
            AppLanguage.KO -> "프로필 및 친구"
        }

    val profileSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Профиль"
            AppLanguage.EN -> "Profile"
            AppLanguage.ZH_TW -> "個人檔案"
            AppLanguage.JA -> "プロフィール"
            AppLanguage.DE -> "Profil"
            AppLanguage.ES -> "Perfil"
            AppLanguage.FR -> "Profil"
            AppLanguage.ID -> "Profil"
            AppLanguage.IT -> "Profilo"
            AppLanguage.PL -> "Profil"
            AppLanguage.PT -> "Perfil"
            AppLanguage.KO -> "프로필"
        }

    val profileSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Имя, фото и код устройства для друзей и локальной сети"
            AppLanguage.EN -> "Display name, photo and device ID for friends and LAN"
            AppLanguage.ZH_TW -> "用於好友與區域網路的顯示名稱、頭像與裝置代碼"
            AppLanguage.JA -> "フレンドとLAN共有のための表示名・写真・デバイスID"
            AppLanguage.DE -> "Anzeigename, Foto und Geräte-ID für Freunde & LAN"
            AppLanguage.ES -> "Nombre, foto e ID de dispositivo para amigos y LAN"
            AppLanguage.FR -> "Nom, photo et ID d'appareil pour les amis et le LAN"
            AppLanguage.ID -> "Nama, foto, dan ID perangkat untuk teman & LAN"
            AppLanguage.IT -> "Nome, foto e ID dispositivo per amici e LAN"
            AppLanguage.PL -> "Nazwa, zdjęcie i kod urządzenia dla znajomych i LAN"
            AppLanguage.PT -> "Nome, foto e ID do dispositivo para amigos e LAN"
            AppLanguage.KO -> "친구 및 LAN 공유를 위한 이름, 사진, 기기 ID"
        }

    val profileDisplayNameLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Имя в приложении"
            AppLanguage.EN -> "Display name"
            AppLanguage.ZH_TW -> "顯示名稱"
            AppLanguage.JA -> "表示名"
            AppLanguage.DE -> "Anzeigename"
            AppLanguage.ES -> "Nombre visible"
            AppLanguage.FR -> "Nom d'affichage"
            AppLanguage.ID -> "Nama tampilan"
            AppLanguage.IT -> "Nome visualizzato"
            AppLanguage.PL -> "Wyświetlana nazwa"
            AppLanguage.PT -> "Nome de exibição"
            AppLanguage.KO -> "표시 이름"
        }

    val profileDisplayNamePlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "Введите имя"
            AppLanguage.EN -> "Enter display name"
            AppLanguage.ZH_TW -> "輸入名稱"
            AppLanguage.JA -> "名前を入力"
            AppLanguage.DE -> "Namen eingeben"
            AppLanguage.ES -> "Ingresa tu nombre"
            AppLanguage.FR -> "Saisir un nom"
            AppLanguage.ID -> "Masukkan nama"
            AppLanguage.IT -> "Inserisci un nome"
            AppLanguage.PL -> "Wpisz nazwę"
            AppLanguage.PT -> "Digite seu nome"
            AppLanguage.KO -> "이름 입력"
        }

    val profileAvatarChangeButton: String
        get() = when (language) {
            AppLanguage.RU -> "Изменить фото"
            AppLanguage.EN -> "Change photo"
            AppLanguage.ZH_TW -> "更換頭像"
            AppLanguage.JA -> "写真を変更"
            AppLanguage.DE -> "Foto ändern"
            AppLanguage.ES -> "Cambiar foto"
            AppLanguage.FR -> "Changer la photo"
            AppLanguage.ID -> "Ubah foto"
            AppLanguage.IT -> "Cambia foto"
            AppLanguage.PL -> "Zmień zdjęcie"
            AppLanguage.PT -> "Alterar foto"
            AppLanguage.KO -> "사진 변경"
        }

    val profileAvatarResetButton: String
        get() = when (language) {
            AppLanguage.RU -> "Убрать"
            AppLanguage.EN -> "Remove"
            AppLanguage.ZH_TW -> "移除"
            AppLanguage.JA -> "削除"
            AppLanguage.DE -> "Entfernen"
            AppLanguage.ES -> "Quitar"
            AppLanguage.FR -> "Supprimer"
            AppLanguage.ID -> "Hapus"
            AppLanguage.IT -> "Rimuovi"
            AppLanguage.PL -> "Usuń"
            AppLanguage.PT -> "Remover"
            AppLanguage.KO -> "제거"
        }

    val profileGoogleEmailLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Email для поиска друзьями (опционально)"
            AppLanguage.EN -> "Email for friends discovery (optional)"
            AppLanguage.ZH_TW -> "供好友尋找的電子郵件（選填）"
            AppLanguage.JA -> "フレンド検索用メール（任意）"
            AppLanguage.DE -> "E-Mail für Freundessuche (optional)"
            AppLanguage.ES -> "Correo para amigos (opcional)"
            AppLanguage.FR -> "E-mail pour les amis (optionnel)"
            AppLanguage.ID -> "Email untuk ditemukan teman (opsional)"
            AppLanguage.IT -> "Email per gli amici (opzionale)"
            AppLanguage.PL -> "E-mail dla znajomych (opcjonalnie)"
            AppLanguage.PT -> "E-mail para amigos (opcional)"
            AppLanguage.KO -> "친구 찾기용 이메일 (선택 사항)"
        }

    val profileGoogleEmailPlaceholder: String
        get() = "name@gmail.com"

    val profileDeviceIdLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Код устройства"
            AppLanguage.EN -> "Device ID"
            AppLanguage.ZH_TW -> "裝置代碼"
            AppLanguage.JA -> "デバイスID"
            AppLanguage.DE -> "Geräte-ID"
            AppLanguage.ES -> "ID del dispositivo"
            AppLanguage.FR -> "ID de l'appareil"
            AppLanguage.ID -> "ID Perangkat"
            AppLanguage.IT -> "ID dispositivo"
            AppLanguage.PL -> "Kod urządzenia"
            AppLanguage.PT -> "ID do dispositivo"
            AppLanguage.KO -> "기기 ID"
        }

    val profileDeviceIdCopiedToast: String
        get() = when (language) {
            AppLanguage.RU -> "Код устройства скопирован"
            AppLanguage.EN -> "Device ID copied"
            AppLanguage.ZH_TW -> "已複製裝置代碼"
            AppLanguage.JA -> "デバイスIDをコピーしました"
            AppLanguage.DE -> "Geräte-ID kopiert"
            AppLanguage.ES -> "ID de dispositivo copiado"
            AppLanguage.FR -> "ID d'appareil copié"
            AppLanguage.ID -> "ID perangkat disalin"
            AppLanguage.IT -> "ID dispositivo copiato"
            AppLanguage.PL -> "Skopiowano kod urządzenia"
            AppLanguage.PT -> "ID do dispositivo copiado"
            AppLanguage.KO -> "기기 ID가 복사되었습니다"
        }

    val profileWelcomeGreetingTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Приветствие при запуске"
            AppLanguage.EN -> "Welcome greeting on launch"
            AppLanguage.ZH_TW -> "啟動時顯示歡迎問候"
            AppLanguage.JA -> "起動時のウェルカムメッセージ"
            AppLanguage.DE -> "Begrüßung beim Start"
            AppLanguage.ES -> "Saludo al iniciar"
            AppLanguage.FR -> "Message de bienvenue au lancement"
            AppLanguage.ID -> "Sapaan selamat datang saat dibuka"
            AppLanguage.IT -> "Messaggio di benvenuto all'avvio"
            AppLanguage.PL -> "Powitanie przy uruchomieniu"
            AppLanguage.PT -> "Boas-vindas ao iniciar"
            AppLanguage.KO -> "시작 시 환영 인사"
        }

    val profileWelcomeGreetingSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Показывать верхний баннер с вашим именем и фото при открытии плеера"
            AppLanguage.EN -> "Show a welcome banner with your name and photo when opening the player"
            AppLanguage.ZH_TW -> "開啟播放器時在頂部顯示您的名稱與頭像問候橫幅"
            AppLanguage.JA -> "アプリ起動時に名前と写真入りのバナーを表示します"
            AppLanguage.DE -> "Zeigt beim Öffnen ein Banner mit deinem Namen und Foto"
            AppLanguage.ES -> "Mostrar un banner superior con tu nombre y foto al abrir el reproductor"
            AppLanguage.FR -> "Afficher une bannière avec votre nom et photo à l'ouverture"
            AppLanguage.ID -> "Tampilkan spanduk dengan nama dan foto Anda saat membuka pemutar"
            AppLanguage.IT -> "Mostra un banner con il tuo nome e la tua foto all'apertura"
            AppLanguage.PL -> "Pokaż baner powitalny z Twoim imieniem i zdjęciem po otwarciu"
            AppLanguage.PT -> "Exibir um banner com seu nome e foto ao abrir o reprodutor"
            AppLanguage.KO -> "플레이어를 열 때 이름과 사진이 담긴 환영 배너 표시"
        }

    fun welcomeGreetingTitle(name: String): String = when (language) {
        AppLanguage.RU -> "С возвращением, $name!"
        AppLanguage.EN -> "Welcome back, $name!"
        AppLanguage.ZH_TW -> "歡迎回來，$name！"
        AppLanguage.JA -> "おかえりなさい、$name さん！"
        AppLanguage.DE -> "Willkommen zurück, $name!"
        AppLanguage.ES -> "¡Hola de nuevo, $name!"
        AppLanguage.FR -> "Bon retour, $name !"
        AppLanguage.ID -> "Selamat datang kembali, $name!"
        AppLanguage.IT -> "Bentornato, $name!"
        AppLanguage.PL -> "Witaj z powrotem, $name!"
        AppLanguage.PT -> "Bem-vindo de volta, $name!"
        AppLanguage.KO -> "다시 오신 것을 환영합니다, $name 님!"
    }

    val welcomeGreetingSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Рады видеть вас снова. Приятного прослушивания!"
            AppLanguage.EN -> "Good to see you again. Enjoy your music!"
            AppLanguage.ZH_TW -> "很高興再次見到您，祝您聆聽愉快！"
            AppLanguage.JA -> "お帰りなさい。音楽をお楽しみください！"
            AppLanguage.DE -> "Schön, dich wiederzusehen. Viel Spaß beim Hören!"
            AppLanguage.ES -> "Qué gusto verte de nuevo. ¡Disfruta tu música!"
            AppLanguage.FR -> "Ravi de vous revoir. Bonne écoute !"
            AppLanguage.ID -> "Senang bertemu lagi. Selamat mendengarkan!"
            AppLanguage.IT -> "Felice di rivederti. Buon ascolto!"
            AppLanguage.PL -> "Miło Cię znów widzieć. Miłego słuchania!"
            AppLanguage.PT -> "Bom te ver novamente. Aproveite suas músicas!"
            AppLanguage.KO -> "다시 만나 반갑습니다. 즐거운 음악 감상 되세요!"
        }

    val profileSavedNotificationTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Профиль обновлён"
            AppLanguage.EN -> "Profile updated"
            AppLanguage.ZH_TW -> "個人檔案已更新"
            AppLanguage.JA -> "プロフィールを更新しました"
            AppLanguage.DE -> "Profil aktualisiert"
            AppLanguage.ES -> "Perfil actualizado"
            AppLanguage.FR -> "Profil mis à jour"
            AppLanguage.ID -> "Profil diperbarui"
            AppLanguage.IT -> "Profilo aggiornato"
            AppLanguage.PL -> "Zaktualizowano profil"
            AppLanguage.PT -> "Perfil atualizado"
            AppLanguage.KO -> "프로필이 업데이트됨"
        }

    val friendsSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Друзья"
            AppLanguage.EN -> "Friends"
            AppLanguage.ZH_TW -> "好友"
            AppLanguage.JA -> "フレンド"
            AppLanguage.DE -> "Freunde"
            AppLanguage.ES -> "Amigos"
            AppLanguage.FR -> "Amis"
            AppLanguage.ID -> "Teman"
            AppLanguage.IT -> "Amici"
            AppLanguage.PL -> "Znajomi"
            AppLanguage.PT -> "Amigos"
            AppLanguage.KO -> "친구"
        }

    val friendsAddPlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "Код устройства друга (DR-...)"
            AppLanguage.EN -> "Friend device ID (DR-...)"
            AppLanguage.ZH_TW -> "好友裝置代碼 (DR-...)"
            AppLanguage.JA -> "フレンドのデバイスID (DR-...)"
            AppLanguage.DE -> "Freundes-Geräte-ID (DR-...)"
            AppLanguage.ES -> "ID de dispositivo del amigo (DR-...)"
            AppLanguage.FR -> "ID d'appareil de l'ami (DR-...)"
            AppLanguage.ID -> "ID perangkat teman (DR-...)"
            AppLanguage.IT -> "ID dispositivo dell'amico (DR-...)"
            AppLanguage.PL -> "Kod urządzenia znajomego (DR-...)"
            AppLanguage.PT -> "ID do dispositivo do amigo (DR-...)"
            AppLanguage.KO -> "친구 기기 ID (DR-...)"
        }

    val friendsAddNamePlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "Имя (опционально)"
            AppLanguage.EN -> "Name (optional)"
            AppLanguage.ZH_TW -> "名稱（選填）"
            AppLanguage.JA -> "名前（任意）"
            AppLanguage.DE -> "Name (optional)"
            AppLanguage.ES -> "Nombre (opcional)"
            AppLanguage.FR -> "Nom (optionnel)"
            AppLanguage.ID -> "Nama (opsional)"
            AppLanguage.IT -> "Nome (opzionale)"
            AppLanguage.PL -> "Nazwa (opcjonalnie)"
            AppLanguage.PT -> "Nome (opcional)"
            AppLanguage.KO -> "이름 (선택 사항)"
        }

    val friendsAddButton: String
        get() = when (language) {
            AppLanguage.RU -> "Добавить"
            AppLanguage.EN -> "Add"
            AppLanguage.ZH_TW -> "新增"
            AppLanguage.JA -> "追加"
            AppLanguage.DE -> "Hinzufügen"
            AppLanguage.ES -> "Agregar"
            AppLanguage.FR -> "Ajouter"
            AppLanguage.ID -> "Tambah"
            AppLanguage.IT -> "Aggiungi"
            AppLanguage.PL -> "Dodaj"
            AppLanguage.PT -> "Adicionar"
            AppLanguage.KO -> "추가"
        }

    val friendsEmptyHint: String
        get() = when (language) {
            AppLanguage.RU -> "Добавьте друзей по коду DR-... или из списка участников в комнате"
            AppLanguage.EN -> "Add friends by DR-... ID or directly from a room members list"
            AppLanguage.ZH_TW -> "透過 DR-... 代碼或直接從房間成員名單新增好友"
            AppLanguage.JA -> "DR-... IDまたはルームのメンバーリストからフレンドを追加できます"
            AppLanguage.DE -> "Füge Freunde per DR-...-ID oder direkt im Raum hinzu"
            AppLanguage.ES -> "Agrega amigos por su ID DR-... o desde los miembros de una sala"
            AppLanguage.FR -> "Ajoutez des amis via leur ID DR-... ou depuis la liste d'une salle"
            AppLanguage.ID -> "Tambahkan teman lewat ID DR-... atau dari daftar anggota ruangan"
            AppLanguage.IT -> "Aggiungi amici tramite ID DR-... o dalla lista partecipanti della stanza"
            AppLanguage.PL -> "Dodaj znajomych kodem DR-... lub z listy uczestników pokoju"
            AppLanguage.PT -> "Adicione amigos pelo ID DR-... ou pela lista de membros da sala"
            AppLanguage.KO -> "DR-... ID 또는 방 참가자 목록에서 친구를 추가하세요"
        }

    val friendsAddedToast: String
        get() = when (language) {
            AppLanguage.RU -> "Добавлено в друзья"
            AppLanguage.EN -> "Added to friends"
            AppLanguage.ZH_TW -> "已加為好友"
            AppLanguage.JA -> "フレンドに追加しました"
            AppLanguage.DE -> "Zu Freunden hinzugefügt"
            AppLanguage.ES -> "Agregado a amigos"
            AppLanguage.FR -> "Ajouté aux amis"
            AppLanguage.ID -> "Ditambahkan ke teman"
            AppLanguage.IT -> "Aggiunto agli amici"
            AppLanguage.PL -> "Dodano do znajomych"
            AppLanguage.PT -> "Adicionado aos amigos"
            AppLanguage.KO -> "친구로 추가됨"
        }

    val friendsCannotAddSelfToast: String
        get() = when (language) {
            AppLanguage.RU -> "Нельзя добавить самого себя в друзья"
            AppLanguage.EN -> "You cannot add yourself as a friend"
            AppLanguage.ZH_TW -> "無法將自己加為好友"
            AppLanguage.JA -> "自分自身をフレンドに追加することはできません"
            AppLanguage.DE -> "Du kannst dich nicht selbst als Freund hinzufügen"
            AppLanguage.ES -> "No puedes agregarte a ti mismo como amigo"
            AppLanguage.FR -> "Vous ne pouvez pas vous ajouter vous-même comme ami"
            AppLanguage.ID -> "Tidak dapat menambahkan diri sendiri sebagai teman"
            AppLanguage.IT -> "Non puoi aggiungere te stesso agli amici"
            AppLanguage.PL -> "Nie możesz dodać samego siebie do znajomych"
            AppLanguage.PT -> "Você não pode adicionar a si mesmo aos amigos"
            AppLanguage.KO -> "자기 자신을 친구로 추가할 수 없습니다"
        }

    val friendsAddActionShort: String
        get() = when (language) {
            AppLanguage.RU -> "В друзья"
            AppLanguage.EN -> "Add friend"
            AppLanguage.ZH_TW -> "加為好友"
            AppLanguage.JA -> "追加"
            AppLanguage.DE -> "Freund +"
            AppLanguage.ES -> "Agregar"
            AppLanguage.FR -> "Ajouter"
            AppLanguage.ID -> "Berteman"
            AppLanguage.IT -> "Aggiungi"
            AppLanguage.PL -> "Znajomy +"
            AppLanguage.PT -> "Amigo +"
            AppLanguage.KO -> "친구 추가"
        }

    val friendsAlreadyAddedBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Друг"
            AppLanguage.EN -> "Friend"
            AppLanguage.ZH_TW -> "好友"
            AppLanguage.JA -> "フレンド"
            AppLanguage.DE -> "Freund"
            AppLanguage.ES -> "Amigo"
            AppLanguage.FR -> "Ami"
            AppLanguage.ID -> "Teman"
            AppLanguage.IT -> "Amico"
            AppLanguage.PL -> "Znajomy"
            AppLanguage.PT -> "Amigo"
            AppLanguage.KO -> "친구"
        }

    val lanFriendsOnlineTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Друзья рядом (Wi‑Fi)"
            AppLanguage.EN -> "Friends nearby (LAN)"
            AppLanguage.ZH_TW -> "附近的好友 (區域網路)"
            AppLanguage.JA -> "近くのフレンド (LAN)"
            AppLanguage.DE -> "Freunde in der Nähe (LAN)"
            AppLanguage.ES -> "Amigos cerca (LAN)"
            AppLanguage.FR -> "Amis à proximité (LAN)"
            AppLanguage.ID -> "Teman di sekitar (LAN)"
            AppLanguage.IT -> "Amici vicini (LAN)"
            AppLanguage.PL -> "Znajomi w pobliżu (LAN)"
            AppLanguage.PT -> "Amigos por perto (LAN)"
            AppLanguage.KO -> "주변 친구 (LAN)"
        }

    val lanFriendsOnlineEmpty: String
        get() = when (language) {
            AppLanguage.RU -> "Друзья в этой сети Wi‑Fi пока не обнаружены"
            AppLanguage.EN -> "No friends detected on this Wi-Fi network yet"
            AppLanguage.ZH_TW -> "目前在此 Wi-Fi 網路尚未偵測到好友"
            AppLanguage.JA -> "このWi-Fiネットワーク上でフレンドはまだ見つかりません"
            AppLanguage.DE -> "Noch keine Freunde in diesem WLAN erkannt"
            AppLanguage.ES -> "Aún no se detectaron amigos en esta red Wi-Fi"
            AppLanguage.FR -> "Aucun ami détecté sur ce réseau Wi-Fi pour l'instant"
            AppLanguage.ID -> "Belum ada teman yang terdeteksi di jaringan Wi-Fi ini"
            AppLanguage.IT -> "Nessun amico rilevato su questa rete Wi-Fi al momento"
            AppLanguage.PL -> "Nie wykryto jeszcze znajomych w tej sieci Wi-Fi"
            AppLanguage.PT -> "Nenhum amigo detectado nesta rede Wi-Fi ainda"
            AppLanguage.KO -> "이 Wi-Fi 네트워크에서 아직 친구를 찾지 못했습니다"
        }

    val lanListenTogetherWithFriendButton: String
        get() = when (language) {
            AppLanguage.RU -> "Слушать вместе"
            AppLanguage.EN -> "Listen together"
            AppLanguage.ZH_TW -> "一起聽"
            AppLanguage.JA -> "一緒に聴く"
            AppLanguage.DE -> "Zusammen hören"
            AppLanguage.ES -> "Escuchar juntos"
            AppLanguage.FR -> "Écouter ensemble"
            AppLanguage.ID -> "Dengar bersama"
            AppLanguage.IT -> "Ascolta insieme"
            AppLanguage.PL -> "Słuchaj razem"
            AppLanguage.PT -> "Ouvir juntos"
            AppLanguage.KO -> "함께 듣기"
        }

    val lanOpenRoomsTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Комнаты рядом"
            AppLanguage.EN -> "Rooms nearby"
            AppLanguage.ZH_TW -> "附近的房間"
            AppLanguage.JA -> "近くのルーム"
            AppLanguage.DE -> "Räume in der Nähe"
            AppLanguage.ES -> "Salas cercanas"
            AppLanguage.FR -> "Salles à proximité"
            AppLanguage.ID -> "Ruangan di sekitar"
            AppLanguage.IT -> "Stanze vicine"
            AppLanguage.PL -> "Pokoje w pobliżu"
            AppLanguage.PT -> "Salas por perto"
            AppLanguage.KO -> "주변 방"
        }

    val lanOpenRoomsEmpty: String
        get() = when (language) {
            AppLanguage.RU -> "Активных комнат в сети пока нет"
            AppLanguage.EN -> "No active rooms nearby yet"
            AppLanguage.ZH_TW -> "附近目前沒有進行中的房間"
            AppLanguage.JA -> "アクティブなルームはまだありません"
            AppLanguage.DE -> "Derzeit keine aktiven Räume in der Nähe"
            AppLanguage.ES -> "No hay salas activas cerca por ahora"
            AppLanguage.FR -> "Aucune salle active à proximité"
            AppLanguage.ID -> "Belum ada ruangan aktif di sekitar"
            AppLanguage.IT -> "Nessuna stanza attiva nelle vicinanze"
            AppLanguage.PL -> "Brak aktywnych pokojów w pobliżu"
            AppLanguage.PT -> "Nenhuma sala ativa por perto no momento"
            AppLanguage.KO -> "주변에 활성화된 방이 없습니다"
        }

    val lanRoomVisibilityLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Доступ к комнате"
            AppLanguage.EN -> "Room access"
            AppLanguage.ZH_TW -> "房間權限"
            AppLanguage.JA -> "ルームの公開設定"
            AppLanguage.DE -> "Raumzugang"
            AppLanguage.ES -> "Acceso a la sala"
            AppLanguage.FR -> "Accès à la salle"
            AppLanguage.ID -> "Akses ruangan"
            AppLanguage.IT -> "Accesso alla stanza"
            AppLanguage.PL -> "Dostęp do pokoju"
            AppLanguage.PT -> "Acesso à sala"
            AppLanguage.KO -> "방 공개 설정"
        }

    val lanRoomVisibilityOpenTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Открытая"
            AppLanguage.EN -> "Open"
            AppLanguage.ZH_TW -> "公開房間"
            AppLanguage.JA -> "オープン"
            AppLanguage.DE -> "Offen"
            AppLanguage.ES -> "Abierta"
            AppLanguage.FR -> "Ouverte"
            AppLanguage.ID -> "Terbuka"
            AppLanguage.IT -> "Aperta"
            AppLanguage.PL -> "Otwarty"
            AppLanguage.PT -> "Aberta"
            AppLanguage.KO -> "공개 방"
        }

    val lanRoomVisibilityOpenDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Видна устройствам в вашей сети Wi‑Fi, быстрый вход без кода"
            AppLanguage.EN -> "Visible on this Wi-Fi network with one-tap join"
            AppLanguage.ZH_TW -> "同網路裝置可見，點擊即可加入"
            AppLanguage.JA -> "同じWi-Fi内のデバイスに表示され、ワンタップで参加できます"
            AppLanguage.DE -> "Im WLAN sichtbar, Beitritt per Fingertipp"
            AppLanguage.ES -> "Visible en la misma red Wi-Fi, unión con un toque"
            AppLanguage.FR -> "Visible sur le réseau Wi-Fi, accès en un geste"
            AppLanguage.ID -> "Terlihat di Wi-Fi yang sama, gabung dengan satu ketukan"
            AppLanguage.IT -> "Visibile sulla rete Wi-Fi con accesso rapido"
            AppLanguage.PL -> "Widoczny w tej sieci Wi-Fi, szybkie dołączanie"
            AppLanguage.PT -> "Visível nesta rede Wi-Fi, entrada com um toque"
            AppLanguage.KO -> "같은 Wi-Fi에서 표시되며 한 번의 탭으로 참여 가능"
        }

    val lanRoomVisibilityPrivateTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Приватная"
            AppLanguage.EN -> "Private"
            AppLanguage.ZH_TW -> "私人房間"
            AppLanguage.JA -> "プライベート"
            AppLanguage.DE -> "Privat"
            AppLanguage.ES -> "Privada"
            AppLanguage.FR -> "Privée"
            AppLanguage.ID -> "Privat"
            AppLanguage.IT -> "Privata"
            AppLanguage.PL -> "Prywatny"
            AppLanguage.PT -> "Privada"
            AppLanguage.KO -> "비공개 방"
        }

    val lanRoomVisibilityPrivateDesc: String
        get() = when (language) {
            AppLanguage.RU -> "Код скрыт в сети; вход по коду или для добавленных друзей"
            AppLanguage.EN -> "Code hidden on LAN; join by code or for added friends"
            AppLanguage.ZH_TW -> "隱藏代碼，僅限輸入代碼或好友加入"
            AppLanguage.JA -> "コードは非公開で、コード入力またはフレンドのみ参加可能"
            AppLanguage.DE -> "Code verborgen; Beitritt nur per Code oder für Freunde"
            AppLanguage.ES -> "Código oculto; solo con código o amigos agregados"
            AppLanguage.FR -> "Code masqué ; accès par code ou réservé aux amis"
            AppLanguage.ID -> "Kode disembunyikan; gabung lewat kode atau khusus teman"
            AppLanguage.IT -> "Codice nascosto; accesso con codice o per amici"
            AppLanguage.PL -> "Kod ukryty; wejście po kodzie lub dla znajomych"
            AppLanguage.PT -> "Código oculto; entrada por código ou para amigos"
            AppLanguage.KO -> "코드 숨김; 코드 입력 또는 추가된 친구만 참여 가능"
        }

    val lanPrivateRoomEnterCodeHint: String
        get() = when (language) {
            AppLanguage.RU -> "По коду"
            AppLanguage.EN -> "Code only"
            AppLanguage.ZH_TW -> "需代碼"
            AppLanguage.JA -> "コード入力"
            AppLanguage.DE -> "Mit Code"
            AppLanguage.ES -> "Por código"
            AppLanguage.FR -> "Par code"
            AppLanguage.ID -> "Pakai kode"
            AppLanguage.IT -> "Con codice"
            AppLanguage.PL -> "Na kod"
            AppLanguage.PT -> "Por código"
            AppLanguage.KO -> "코드 필요"
        }

    val lanFriendJoinDeniedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Не удалось войти в комнату"
            AppLanguage.EN -> "Unable to join room"
            AppLanguage.ZH_TW -> "無法加入房間"
            AppLanguage.JA -> "ルームに参加できませんでした"
            AppLanguage.DE -> "Beitritt fehlgeschlagen"
            AppLanguage.ES -> "No se pudo unir a la sala"
            AppLanguage.FR -> "Impossible de rejoindre la salle"
            AppLanguage.ID -> "Tidak dapat bergabung ke ruangan"
            AppLanguage.IT -> "Impossibile unirsi alla stanza"
            AppLanguage.PL -> "Nie udało się dołączyć do pokoju"
            AppLanguage.PT -> "Não foi possível entrar na sala"
            AppLanguage.KO -> "방에 참여할 수 없음"
        }

    val lanFriendJoinDeniedSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "У комнаты приватный доступ — попросите друга добавить вас или введите код"
            AppLanguage.EN -> "This room is private — ask your friend to add you or enter the room code"
            AppLanguage.ZH_TW -> "此為私人房間，請對方加您為好友或輸入房間代碼"
            AppLanguage.JA -> "非公開ルームです。フレンド登録またはルームコードの入力が必要です"
            AppLanguage.DE -> "Dieser Raum ist privat — bitte um Freundschaft oder Raumcode"
            AppLanguage.ES -> "La sala es privada; pide a tu amigo que te agregue o ingresa el código"
            AppLanguage.FR -> "Cette salle est privée — demandez à votre ami de vous ajouter ou entrez le code"
            AppLanguage.ID -> "Ruangan ini privat — minta teman menambahkan Anda atau masukkan kode"
            AppLanguage.IT -> "Questa stanza è privata — chiedi al tuo amico di aggiungerti o inserisci il codice"
            AppLanguage.PL -> "Ten pokój jest prywatny — poproś znajomego o dodanie lub wpisz kod"
            AppLanguage.PT -> "Esta sala é privada — peça ao seu amigo para adicionar você ou digite o código"
            AppLanguage.KO -> "비공개 방입니다. 친구에게 추가를 요청하거나 방 코드를 입력하세요"
        }

    val lanInviteSentTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Приглашение отправлено"
            AppLanguage.EN -> "Invite sent"
            AppLanguage.ZH_TW -> "已傳送邀請"
            AppLanguage.JA -> "招待を送信しました"
            AppLanguage.DE -> "Einladung gesendet"
            AppLanguage.ES -> "Invitación enviada"
            AppLanguage.FR -> "Invitation envoyée"
            AppLanguage.ID -> "Undangan terkirim"
            AppLanguage.IT -> "Invito inviato"
            AppLanguage.PL -> "Wysłano zaproszenie"
            AppLanguage.PT -> "Convite enviado"
            AppLanguage.KO -> "초대를 보냈습니다"
        }

    fun lanIncomingInviteTitle(senderName: String): String = when (language) {
        AppLanguage.RU -> "$senderName приглашает слушать вместе"
        AppLanguage.EN -> "$senderName invites you to listen together"
        AppLanguage.ZH_TW -> "$senderName 邀請您一起聽音樂"
        AppLanguage.JA -> "$senderName さんから一緒に聴く招待が届きました"
        AppLanguage.DE -> "$senderName lädt dich zum gemeinsamen Hören ein"
        AppLanguage.ES -> "$senderName te invita a escuchar juntos"
        AppLanguage.FR -> "$senderName vous invite à écouter ensemble"
        AppLanguage.ID -> "$senderName mengundang Anda mendengarkan bersama"
        AppLanguage.IT -> "$senderName ti invita ad ascoltare insieme"
        AppLanguage.PL -> "$senderName zaprasza do wspólnego słuchania"
        AppLanguage.PT -> "$senderName convida você para ouvir juntos"
        AppLanguage.KO -> "$senderName 님이 함께 듣기에 초대했습니다"
    }

    val lanIncomingInviteSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Нажмите «Войти», чтобы подключиться к комнате"
            AppLanguage.EN -> "Tap Join to enter the shared room"
            AppLanguage.ZH_TW -> "點擊「加入」即可進入共享房間"
            AppLanguage.JA -> "「参加」をタップして共有ルームに入ります"
            AppLanguage.DE -> "Tippe auf Beitreten, um den Raum zu betreten"
            AppLanguage.ES -> "Toca Unirse para entrar a la sala compartida"
            AppLanguage.FR -> "Appuyez sur Rejoindre pour entrer dans la salle"
            AppLanguage.ID -> "Ketuk Gabung untuk masuk ke ruangan bersama"
            AppLanguage.IT -> "Tocca Unisciti per entrare nella stanza condivisa"
            AppLanguage.PL -> "Dotknij Dołącz, aby wejść do wspólnego pokoju"
            AppLanguage.PT -> "Toque em Entrar para acessar a sala compartilhada"
            AppLanguage.KO -> "공유 방에 들어가려면 참여를 탭하세요"
        }

    val catGoogleDrive: String
        get() = when (language) {
            AppLanguage.RU -> "Google Диск и облако"
            AppLanguage.EN -> "Google Drive & Cloud"
            AppLanguage.ZH_TW -> "Google 雲端硬碟"
            AppLanguage.JA -> "Google ドライブ"
            AppLanguage.DE -> "Google Drive & Cloud"
            AppLanguage.ES -> "Google Drive y nube"
            AppLanguage.FR -> "Google Drive et cloud"
            AppLanguage.ID -> "Google Drive & Cloud"
            AppLanguage.IT -> "Google Drive e cloud"
            AppLanguage.PL -> "Dysk Google i chmura"
            AppLanguage.PT -> "Google Drive e nuvem"
            AppLanguage.KO -> "Google 드라이브"
        }

    val driveSectionSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Привязка Google-аккаунта, ручная синхронизация папок и загрузка треков"
            AppLanguage.EN -> "Google account sign-in, manual folder sync, and cloud downloads"
            AppLanguage.ZH_TW -> "連結 Google 帳戶、手動同步資料夾與雲端下載"
            AppLanguage.JA -> "Googleアカウント連携・手動フォルダ同期・クラウド取得"
            AppLanguage.DE -> "Google-Konto verbinden, Ordner manuell synchronisieren & laden"
            AppLanguage.ES -> "Cuenta de Google, sincronización manual y descargas en la nube"
            AppLanguage.FR -> "Compte Google, synchronisation manuelle et téléchargements"
            AppLanguage.ID -> "Tautkan akun Google, sinkronkan folder manual & unduh musik"
            AppLanguage.IT -> "Account Google, sincronizzazione manuale e download dal cloud"
            AppLanguage.PL -> "Konto Google, ręczna synchronizacja folderów i pobieranie"
            AppLanguage.PT -> "Conta Google, sincronização manual de pastas e downloads"
            AppLanguage.KO -> "Google 계정 연결, 수동 폴더 동기화 및 클라우드 다운로드"
        }

    val driveSignInBrowserButton: String
        get() = when (language) {
            AppLanguage.RU -> "Войти через Google (браузер PKCE)"
            AppLanguage.EN -> "Sign in with Google (Browser PKCE)"
            AppLanguage.ZH_TW -> "透過 Google 瀏覽器登入 (PKCE)"
            AppLanguage.JA -> "Google でログイン (ブラウザ PKCE)"
            AppLanguage.DE -> "Mit Google anmelden (Browser PKCE)"
            AppLanguage.ES -> "Iniciar sesión con Google (Navegador PKCE)"
            AppLanguage.FR -> "Se connecter avec Google (Navigateur PKCE)"
            AppLanguage.ID -> "Masuk dengan Google (Browser PKCE)"
            AppLanguage.IT -> "Accedi con Google (Browser PKCE)"
            AppLanguage.PL -> "Zaloguj przez Google (Przeglądarka PKCE)"
            AppLanguage.PT -> "Entrar com Google (Navegador PKCE)"
            AppLanguage.KO -> "Google 로그인 (브라우저 PKCE)"
        }

    val driveOAuthClientIdLabel: String
        get() = when (language) {
            AppLanguage.RU -> "OAuth Client ID (для браузерного PKCE-входа)"
            AppLanguage.EN -> "OAuth Client ID (for Browser PKCE sign-in)"
            AppLanguage.ZH_TW -> "OAuth 用戶端 ID (用於瀏覽器 PKCE 登入)"
            AppLanguage.JA -> "OAuth クライアント ID (ブラウザ PKCE 用)"
            AppLanguage.DE -> "OAuth-Client-ID (für Browser-PKCE-Anmeldung)"
            AppLanguage.ES -> "OAuth Client ID (para inicio PKCE en navegador)"
            AppLanguage.FR -> "ID client OAuth (connexion navigateur PKCE)"
            AppLanguage.ID -> "OAuth Client ID (untuk masuk Browser PKCE)"
            AppLanguage.IT -> "OAuth Client ID (per accesso Browser PKCE)"
            AppLanguage.PL -> "OAuth Client ID (logowanie PKCE w przeglądarce)"
            AppLanguage.PT -> "OAuth Client ID (login via navegador PKCE)"
            AppLanguage.KO -> "OAuth 클라이언트 ID (브라우저 PKCE 로그인용)"
        }

    val driveOAuthClientIdPlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "xxxx.apps.googleusercontent.com"
            AppLanguage.EN -> "xxxx.apps.googleusercontent.com"
            AppLanguage.ZH_TW -> "xxxx.apps.googleusercontent.com"
            AppLanguage.JA -> "xxxx.apps.googleusercontent.com"
            AppLanguage.DE -> "xxxx.apps.googleusercontent.com"
            AppLanguage.ES -> "xxxx.apps.googleusercontent.com"
            AppLanguage.FR -> "xxxx.apps.googleusercontent.com"
            AppLanguage.ID -> "xxxx.apps.googleusercontent.com"
            AppLanguage.IT -> "xxxx.apps.googleusercontent.com"
            AppLanguage.PL -> "xxxx.apps.googleusercontent.com"
            AppLanguage.PT -> "xxxx.apps.googleusercontent.com"
            AppLanguage.KO -> "xxxx.apps.googleusercontent.com"
        }

    val driveClientIdMissingNotice: String
        get() = when (language) {
            AppLanguage.RU -> "Укажите OAuth Client ID или используйте вход по OAuth-токену"
            AppLanguage.EN -> "Enter an OAuth Client ID or use OAuth token sign-in"
            AppLanguage.ZH_TW -> "請輸入 OAuth 用戶端 ID 或使用 OAuth 權杖登入"
            AppLanguage.JA -> "OAuth クライアント ID を入力するか、OAuth トークンでログインしてください"
            AppLanguage.DE -> "OAuth-Client-ID eingeben oder per OAuth-Token anmelden"
            AppLanguage.ES -> "Ingresa un Client ID de OAuth o inicia sesión con token OAuth"
            AppLanguage.FR -> "Saisissez un ID client OAuth ou utilisez un jeton OAuth"
            AppLanguage.ID -> "Masukkan OAuth Client ID atau gunakan masuk token OAuth"
            AppLanguage.IT -> "Inserisci un OAuth Client ID o accedi con token OAuth"
            AppLanguage.PL -> "Podaj OAuth Client ID lub zaloguj się tokenem OAuth"
            AppLanguage.PT -> "Informe um OAuth Client ID ou entre com token OAuth"
            AppLanguage.KO -> "OAuth 클라이언트 ID를 입력하거나 OAuth 토큰으로 로그인하세요"
        }

    val driveTokenSignInToggle: String
        get() = when (language) {
            AppLanguage.RU -> "Вход по OAuth-токену / коду авторизации"
            AppLanguage.EN -> "Sign in with OAuth token or auth code"
            AppLanguage.ZH_TW -> "使用 OAuth 權杖或授權碼登入"
            AppLanguage.JA -> "OAuth トークンまたは認証コードでログイン"
            AppLanguage.DE -> "Mit OAuth-Token oder Auth-Code anmelden"
            AppLanguage.ES -> "Iniciar sesión con token o código OAuth"
            AppLanguage.FR -> "Se connecter avec un jeton ou code OAuth"
            AppLanguage.ID -> "Masuk dengan token OAuth atau kode otorisasi"
            AppLanguage.IT -> "Accedi con token OAuth o codice"
            AppLanguage.PL -> "Zaloguj tokenem OAuth lub kodem"
            AppLanguage.PT -> "Entrar com token OAuth ou código"
            AppLanguage.KO -> "OAuth 토큰 또는 인증 코드로 로그인"
        }

    val driveTokenInputPlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "Вставьте ya29... токен, код или URL редиректа"
            AppLanguage.EN -> "Paste ya29... token, auth code, or redirect URL"
            AppLanguage.ZH_TW -> "貼上 ya29... 權杖、授權碼或重新導向網址"
            AppLanguage.JA -> "ya29... トークン、認証コード、またはリダイレクトURLを貼付"
            AppLanguage.DE -> "ya29...-Token, Auth-Code oder Redirect-URL einfügen"
            AppLanguage.ES -> "Pega token ya29..., código o URL de redirección"
            AppLanguage.FR -> "Collez le jeton ya29..., code ou URL de redirection"
            AppLanguage.ID -> "Tempel token ya29..., kode, atau URL pengalihan"
            AppLanguage.IT -> "Incolla token ya29..., codice o URL di reindirizzamento"
            AppLanguage.PL -> "Wklej token ya29..., kod lub adres przekierowania"
            AppLanguage.PT -> "Cole o token ya29..., código ou URL de redirecionamento"
            AppLanguage.KO -> "ya29... 토큰, 코드 또는 리디렉션 URL 붙여넣기"
        }

    val driveTokenConnectButton: String
        get() = when (language) {
            AppLanguage.RU -> "Подключить"
            AppLanguage.EN -> "Connect"
            AppLanguage.ZH_TW -> "連線"
            AppLanguage.JA -> "接続"
            AppLanguage.DE -> "Verbinden"
            AppLanguage.ES -> "Conectar"
            AppLanguage.FR -> "Connecter"
            AppLanguage.ID -> "Hubungkan"
            AppLanguage.IT -> "Connetti"
            AppLanguage.PL -> "Połącz"
            AppLanguage.PT -> "Conectar"
            AppLanguage.KO -> "연결"
        }

    val driveSignOutButton: String
        get() = when (language) {
            AppLanguage.RU -> "Выйти из Google-аккаунта"
            AppLanguage.EN -> "Sign out of Google account"
            AppLanguage.ZH_TW -> "登出 Google 帳戶"
            AppLanguage.JA -> "Google アカウントからログアウト"
            AppLanguage.DE -> "Vom Google-Konto abmelden"
            AppLanguage.ES -> "Cerrar sesión de cuenta de Google"
            AppLanguage.FR -> "Se déconnecter du compte Google"
            AppLanguage.ID -> "Keluar dari akun Google"
            AppLanguage.IT -> "Esci dall'account Google"
            AppLanguage.PL -> "Wyloguj się z konta Google"
            AppLanguage.PT -> "Sair da conta Google"
            AppLanguage.KO -> "Google 계정 로그아웃"
        }

    val driveConnectedStatusTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Google-аккаунт подключён"
            AppLanguage.EN -> "Google account connected"
            AppLanguage.ZH_TW -> "已連結 Google 帳戶"
            AppLanguage.JA -> "Google アカウント連携済み"
            AppLanguage.DE -> "Google-Konto verbunden"
            AppLanguage.ES -> "Cuenta de Google conectada"
            AppLanguage.FR -> "Compte Google connecté"
            AppLanguage.ID -> "Akun Google terhubung"
            AppLanguage.IT -> "Account Google collegato"
            AppLanguage.PL -> "Konto Google połączone"
            AppLanguage.PT -> "Conta Google conectada"
            AppLanguage.KO -> "Google 계정 연결됨"
        }

    val driveSignedOutTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Google-аккаунт отвязан"
            AppLanguage.EN -> "Signed out of Google account"
            AppLanguage.ZH_TW -> "已登出 Google 帳戶"
            AppLanguage.JA -> "Google アカウントを解除しました"
            AppLanguage.DE -> "Google-Konto getrennt"
            AppLanguage.ES -> "Sesión de Google cerrada"
            AppLanguage.FR -> "Compte Google déconnecté"
            AppLanguage.ID -> "Akun Google dilepas"
            AppLanguage.IT -> "Account Google scollegato"
            AppLanguage.PL -> "Odłączono konto Google"
            AppLanguage.PT -> "Conta Google desconectada"
            AppLanguage.KO -> "Google 계정 연결 해제됨"
        }

    val driveAuthFailedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Не удалось войти в Google"
            AppLanguage.EN -> "Google sign-in failed"
            AppLanguage.ZH_TW -> "Google 登入失敗"
            AppLanguage.JA -> "Google ログインに失敗しました"
            AppLanguage.DE -> "Google-Anmeldung fehlgeschlagen"
            AppLanguage.ES -> "Error al iniciar sesión con Google"
            AppLanguage.FR -> "Échec de la connexion Google"
            AppLanguage.ID -> "Gagal masuk ke Google"
            AppLanguage.IT -> "Accesso Google non riuscito"
            AppLanguage.PL -> "Logowanie Google nie powiodło się"
            AppLanguage.PT -> "Falha ao entrar no Google"
            AppLanguage.KO -> "Google 로그인 실패"
        }

    val driveFoldersSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Папки для синхронизации (из включённых)"
            AppLanguage.EN -> "Folders to sync (from enabled library folders)"
            AppLanguage.ZH_TW -> "要同步的資料夾（僅限已啟用的媒體庫資料夾）"
            AppLanguage.JA -> "同期するフォルダ（有効なライブラリフォルダのみ）"
            AppLanguage.DE -> "Ordner für Synchronisation (nur aktivierte)"
            AppLanguage.ES -> "Carpetas para sincronizar (solo activadas)"
            AppLanguage.FR -> "Dossiers à synchroniser (dossiers activés)"
            AppLanguage.ID -> "Folder untuk disinkronkan (dari folder aktif)"
            AppLanguage.IT -> "Cartelle da sincronizzare (solo abilitate)"
            AppLanguage.PL -> "Foldery do synchronizacji (z włączonych)"
            AppLanguage.PT -> "Pastas para sincronizar (apenas ativas)"
            AppLanguage.KO -> "동기화할 폴더 (활성화된 폴더만)"
        }

    val driveNoIncludedFoldersHint: String
        get() = when (language) {
            AppLanguage.RU -> "Включите хотя бы одну локальную папку в разделе «Папки с музыкой», чтобы выбрать её для синхронизации."
            AppLanguage.EN -> "Enable at least one local folder in Music Folders first to select it for Drive sync."
            AppLanguage.ZH_TW -> "請先在「音樂資料夾」中啟用至少一個資料夾，才能勾選同步。"
            AppLanguage.JA -> "「音楽フォルダ」で1つ以上のローカルフォルダを有効にすると同期対象に選べます。"
            AppLanguage.DE -> "Aktiviere zuerst mindestens einen Musikordner, um ihn für Drive auszuwählen."
            AppLanguage.ES -> "Activa al menos una carpeta local en Carpetas de música para sincronizarla."
            AppLanguage.FR -> "Activez d'abord au moins un dossier dans Dossiers de musique."
            AppLanguage.ID -> "Aktifkan minimal satu folder musik lokal terlebih dahulu untuk memilih sinkronisasi."
            AppLanguage.IT -> "Abilita prima almeno una cartella locale in Cartelle musicali."
            AppLanguage.PL -> "Włącz najpierw przynajmniej jeden folder lokalny w sekcji Foldery muzyczne."
            AppLanguage.PT -> "Ative primeiro pelo menos uma pasta local em Pastas de música."
            AppLanguage.KO -> "먼저 음악 폴더에서 로컬 폴더를 하나 이상 활성화하세요."
        }

    val driveSyncNowButton: String
        get() = when (language) {
            AppLanguage.RU -> "Синхронизировать выбранные релизы"
            AppLanguage.EN -> "Sync selected releases now"
            AppLanguage.ZH_TW -> "立即同步已選作品"
            AppLanguage.JA -> "選択したリリースを今すぐ同期"
            AppLanguage.DE -> "Ausgewählte Releases jetzt synchronisieren"
            AppLanguage.ES -> "Sincronizar lanzamientos seleccionados"
            AppLanguage.FR -> "Synchroniser les sorties sélectionnées"
            AppLanguage.ID -> "Sinkronkan rilisan terpilih sekarang"
            AppLanguage.IT -> "Sincronizza uscite selezionate"
            AppLanguage.PL -> "Synchronizuj wybrane wydania"
            AppLanguage.PT -> "Sincronizar lançamentos selecionados"
            AppLanguage.KO -> "선택한 릴리스 지금 동기화"
        }

    fun driveSyncProgressLabel(uploaded: Int, total: Int): String = when (language) {
        AppLanguage.RU -> "Загружено $uploaded из $total файлов"
        AppLanguage.EN -> "Uploaded $uploaded of $total files"
        AppLanguage.ZH_TW -> "已上傳 $uploaded / $total 個檔案"
        AppLanguage.JA -> "$total 件中 $uploaded 件をアップロード済み"
        AppLanguage.DE -> "$uploaded von $total Dateien hochgeladen"
        AppLanguage.ES -> "Subidos $uploaded de $total archivos"
        AppLanguage.FR -> "$uploaded sur $total fichiers envoyés"
        AppLanguage.ID -> "Diunggah $uploaded dari $total file"
        AppLanguage.IT -> "Caricati $uploaded di $total file"
        AppLanguage.PL -> "Przesłano $uploaded z $total plików"
        AppLanguage.PT -> "Enviados $uploaded de $total arquivos"
        AppLanguage.KO -> "${total}개 중 ${uploaded}개 파일 업로드됨"
    }

    fun driveSyncCompletedSummary(uploaded: Int, skipped: Int, failed: Int): String = when (language) {
        AppLanguage.RU -> "Синхронизация завершена: загружено $uploaded, пропущено $skipped, ошибок $failed"
        AppLanguage.EN -> "Sync complete: $uploaded uploaded, $skipped already up-to-date, $failed failed"
        AppLanguage.ZH_TW -> "同步完成：上傳 $uploaded、略過 $skipped、失敗 $failed"
        AppLanguage.JA -> "同期完了：アップロード $uploaded、スキップ $skipped、失敗 $failed"
        AppLanguage.DE -> "Fertig: $uploaded hochgeladen, $skipped übersprungen, $failed Fehler"
        AppLanguage.ES -> "Sincronizado: $uploaded subidos, $skipped omitidos, $failed errores"
        AppLanguage.FR -> "Terminé : $uploaded envoyés, $skipped ignorés, $failed échecs"
        AppLanguage.ID -> "Sinkronisasi selesai: $uploaded diunggah, $skipped dilewati, $failed gagal"
        AppLanguage.IT -> "Completato: $uploaded caricati, $skipped saltati, $failed errori"
        AppLanguage.PL -> "Zakończono: wysłano $uploaded, pominięto $skipped, błędów $failed"
        AppLanguage.PT -> "Concluído: $uploaded enviados, $skipped ignorados, $failed falhas"
        AppLanguage.KO -> "동기화 완료: 업로드 $uploaded, 건너뜀 $skipped, 실패 $failed"
    }

    val driveOpenCloudLibraryButton: String
        get() = when (language) {
            AppLanguage.RU -> "Облачная медиатека Google Диска"
            AppLanguage.EN -> "Google Drive Cloud Library"
            AppLanguage.ZH_TW -> "Google 雲端硬碟媒體庫"
            AppLanguage.JA -> "Google ドライブ クラウドライブラリ"
            AppLanguage.DE -> "Google Drive Cloud-Mediathek"
            AppLanguage.ES -> "Biblioteca en la nube de Google Drive"
            AppLanguage.FR -> "Bibliothèque cloud Google Drive"
            AppLanguage.ID -> "Perpustakaan Cloud Google Drive"
            AppLanguage.IT -> "Libreria Cloud Google Drive"
            AppLanguage.PL -> "Chmurowa biblioteka Dysku Google"
            AppLanguage.PT -> "Biblioteca na nuvem do Google Drive"
            AppLanguage.KO -> "Google 드라이브 클라우드 라이브러리"
        }

    val driveCloudLibrarySubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Папка «Dentarune Music» на вашем Google Диске"
            AppLanguage.EN -> "Folder \"Dentarune Music\" on your Google Drive"
            AppLanguage.ZH_TW -> "您 Google 雲端硬碟中的「Dentarune Music」資料夾"
            AppLanguage.JA -> "Google ドライブ内の「Dentarune Music」フォルダ"
            AppLanguage.DE -> "Ordner „Dentarune Music“ in deinem Google Drive"
            AppLanguage.ES -> "Carpeta «Dentarune Music» en tu Google Drive"
            AppLanguage.FR -> "Dossier « Dentarune Music » sur votre Google Drive"
            AppLanguage.ID -> "Folder \"Dentarune Music\" di Google Drive Anda"
            AppLanguage.IT -> "Cartella \"Dentarune Music\" su Google Drive"
            AppLanguage.PL -> "Folder „Dentarune Music” na Dysku Google"
            AppLanguage.PT -> "Pasta \"Dentarune Music\" no seu Google Drive"
            AppLanguage.KO -> "Google 드라이브의 \"Dentarune Music\" 폴더"
        }

    val driveCloudRefreshButton: String
        get() = when (language) {
            AppLanguage.RU -> "Обновить"
            AppLanguage.EN -> "Refresh"
            AppLanguage.ZH_TW -> "重新整理"
            AppLanguage.JA -> "更新"
            AppLanguage.DE -> "Aktualisieren"
            AppLanguage.ES -> "Actualizar"
            AppLanguage.FR -> "Actualiser"
            AppLanguage.ID -> "Segarkan"
            AppLanguage.IT -> "Aggiorna"
            AppLanguage.PL -> "Odśwież"
            AppLanguage.PT -> "Atualizar"
            AppLanguage.KO -> "새로고침"
        }

    val driveCloudEmptyHint: String
        get() = when (language) {
            AppLanguage.RU -> "В папке «Dentarune Music» на Google Диске пока нет синхронизированных релизов."
            AppLanguage.EN -> "No synced releases found inside \"Dentarune Music\" on Google Drive yet."
            AppLanguage.ZH_TW -> "Google 雲端硬碟的「Dentarune Music」資料夾中尚無已同步的作品。"
            AppLanguage.JA -> "Google ドライブの「Dentarune Music」内にまだ同期済みのリリースがありません。"
            AppLanguage.DE -> "Noch keine Releases in „Dentarune Music“ auf Google Drive gefunden."
            AppLanguage.ES -> "Aún no hay lanzamientos sincronizados en «Dentarune Music» en Google Drive."
            AppLanguage.FR -> "Aucune sortie synchronisée trouvée dans « Dentarune Music »."
            AppLanguage.ID -> "Belum ada rilisan tersinkronisasi di \"Dentarune Music\" pada Google Drive."
            AppLanguage.IT -> "Nessuna uscita trovata in \"Dentarune Music\" su Google Drive."
            AppLanguage.PL -> "Brak zsynchronizowanych wydań w „Dentarune Music” na Dysku Google."
            AppLanguage.PT -> "Nenhum lançamento sincronizado encontrado em \"Dentarune Music\"."
            AppLanguage.KO -> "Google 드라이브의 \"Dentarune Music\"에 아직 동기화된 릴리스가 없습니다."
        }

    val driveDownloadTrackButton: String
        get() = when (language) {
            AppLanguage.RU -> "Скачать"
            AppLanguage.EN -> "Download"
            AppLanguage.ZH_TW -> "下載"
            AppLanguage.JA -> "ダウンロード"
            AppLanguage.DE -> "Laden"
            AppLanguage.ES -> "Descargar"
            AppLanguage.FR -> "Télécharger"
            AppLanguage.ID -> "Unduh"
            AppLanguage.IT -> "Scarica"
            AppLanguage.PL -> "Pobierz"
            AppLanguage.PT -> "Baixar"
            AppLanguage.KO -> "다운로드"
        }

    val driveDownloadWholeFolderButton: String
        get() = when (language) {
            AppLanguage.RU -> "Скачать всю папку"
            AppLanguage.EN -> "Download whole folder"
            AppLanguage.ZH_TW -> "下載整個資料夾"
            AppLanguage.JA -> "フォルダ全体をダウンロード"
            AppLanguage.DE -> "Ganzen Ordner laden"
            AppLanguage.ES -> "Descargar toda la carpeta"
            AppLanguage.FR -> "Télécharger tout le dossier"
            AppLanguage.ID -> "Unduh seluruh folder"
            AppLanguage.IT -> "Scarica tutta la cartella"
            AppLanguage.PL -> "Pobierz cały folder"
            AppLanguage.PT -> "Baixar toda a pasta"
            AppLanguage.KO -> "전체 폴더 다운로드"
        }

    fun driveDownloadingProgressLabel(done: Int, total: Int): String = when (language) {
        AppLanguage.RU -> "Скачивание с Google Диска: $done из $total"
        AppLanguage.EN -> "Downloading from Google Drive: $done of $total"
        AppLanguage.ZH_TW -> "正在從 Google 雲端硬碟下載：$done / $total"
        AppLanguage.JA -> "Google ドライブからダウンロード中：$done / $total"
        AppLanguage.DE -> "Download von Google Drive: $done von $total"
        AppLanguage.ES -> "Descargando de Google Drive: $done de $total"
        AppLanguage.FR -> "Téléchargement depuis Drive : $done sur $total"
        AppLanguage.ID -> "Mengunduh dari Google Drive: $done dari $total"
        AppLanguage.IT -> "Download da Google Drive: $done di $total"
        AppLanguage.PL -> "Pobieranie z Dysku Google: $done z $total"
        AppLanguage.PT -> "Baixando do Google Drive: $done de $total"
        AppLanguage.KO -> "Google 드라이브에서 다운로드 중: $done / $total"
    }

    val driveDownloadCompletedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Загружено с Google Диска"
            AppLanguage.EN -> "Downloaded from Google Drive"
            AppLanguage.ZH_TW -> "已從 Google 雲端硬碟下載"
            AppLanguage.JA -> "Google ドライブから保存しました"
            AppLanguage.DE -> "Von Google Drive geladen"
            AppLanguage.ES -> "Descargado de Google Drive"
            AppLanguage.FR -> "Téléchargé depuis Google Drive"
            AppLanguage.ID -> "Diunduh dari Google Drive"
            AppLanguage.IT -> "Scaricato da Google Drive"
            AppLanguage.PL -> "Pobrano z Dysku Google"
            AppLanguage.PT -> "Baixado do Google Drive"
            AppLanguage.KO -> "Google 드라이브에서 다운로드 완료"
        }

    val driveDownloadFailedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Ошибка скачивания с Google Диска"
            AppLanguage.EN -> "Google Drive download failed"
            AppLanguage.ZH_TW -> "從 Google 雲端硬碟下載失敗"
            AppLanguage.JA -> "Google ドライブからのダウンロードに失敗"
            AppLanguage.DE -> "Google Drive-Download fehlgeschlagen"
            AppLanguage.ES -> "Error al descargar de Google Drive"
            AppLanguage.FR -> "Échec du téléchargement Google Drive"
            AppLanguage.ID -> "Gagal mengunduh dari Google Drive"
            AppLanguage.IT -> "Download da Google Drive non riuscito"
            AppLanguage.PL -> "Błąd pobierania z Dysku Google"
            AppLanguage.PT -> "Falha ao baixar do Google Drive"
            AppLanguage.KO -> "Google 드라이브 다운로드 실패"
        }

    val driveSyncFailedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Ошибка синхронизации с Google Диском"
            AppLanguage.EN -> "Google Drive sync failed"
            AppLanguage.ZH_TW -> "Google 雲端硬碟同步失敗"
            AppLanguage.JA -> "Google ドライブ同期に失敗しました"
            AppLanguage.DE -> "Google Drive-Synchronisation fehlgeschlagen"
            AppLanguage.ES -> "Error de sincronización con Google Drive"
            AppLanguage.FR -> "Échec de la synchronisation Google Drive"
            AppLanguage.ID -> "Gagal menyinkronkan dengan Google Drive"
            AppLanguage.IT -> "Sincronizzazione Google Drive non riuscita"
            AppLanguage.PL -> "Błąd synchronizacji z Dyskiem Google"
            AppLanguage.PT -> "Falha na sincronização com Google Drive"
            AppLanguage.KO -> "Google 드라이브 동기화 실패"
        }

    val statsRefreshAction: String
        get() = when (language) {
            AppLanguage.RU -> "Обновить статистику"
            AppLanguage.EN -> "Refresh statistics"
            AppLanguage.ZH_TW -> "重新整理統計"
            AppLanguage.JA -> "統計を更新"
            AppLanguage.DE -> "Statistik aktualisieren"
            AppLanguage.ES -> "Actualizar estadísticas"
            AppLanguage.FR -> "Actualiser les statistiques"
            AppLanguage.ID -> "Segarkan statistik"
            AppLanguage.IT -> "Aggiorna statistiche"
            AppLanguage.PL -> "Odśwież statystyki"
            AppLanguage.PT -> "Atualizar estatísticas"
            AppLanguage.KO -> "통계 새로고침"
        }

    val networkModesDialogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Трансляция и совместное прослушивание"
            AppLanguage.EN -> "Cast & Listen Together"
            AppLanguage.ZH_TW -> "投放與一起聆聽"
            AppLanguage.JA -> "キャストと一緒聴き"
            AppLanguage.DE -> "Streamen & Gemeinsam hören"
            AppLanguage.ES -> "Transmitir y escuchar juntos"
            AppLanguage.FR -> "Diffuser et écouter ensemble"
            AppLanguage.ID -> "Transmisi & Dengar Bersama"
            AppLanguage.IT -> "Trasmetti e ascolta insieme"
            AppLanguage.PL -> "Transmisja i wspólne słuchanie"
            AppLanguage.PT -> "Transmitir e ouvir juntos"
            AppLanguage.KO -> "전송 및 함께 듣기"
        }

    val networkModesDialogSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выберите режим воспроизведения по локальной сети"
            AppLanguage.EN -> "Choose a local network playback mode"
            AppLanguage.ZH_TW -> "選擇區域網路播放模式"
            AppLanguage.JA -> "ローカルネットワーク再生モードを選択"
            AppLanguage.DE -> "Wähle einen Wiedergabemodus im lokalen Netzwerk"
            AppLanguage.ES -> "Elige un modo de reproducción en red local"
            AppLanguage.FR -> "Choisissez un mode de lecture sur le réseau local"
            AppLanguage.ID -> "Pilih mode pemutaran jaringan lokal"
            AppLanguage.IT -> "Scegli una modalità di riproduzione sulla rete locale"
            AppLanguage.PL -> "Wybierz tryb odtwarzania w sieci lokalnej"
            AppLanguage.PT -> "Escolha um modo de reprodução na rede local"
            AppLanguage.KO -> "로컬 네트워크 재생 모드를 선택하세요"
        }

    val castModeTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Трансляция"
            AppLanguage.EN -> "Cast"
            AppLanguage.ZH_TW -> "投放"
            AppLanguage.JA -> "キャスト"
            AppLanguage.DE -> "Streamen"
            AppLanguage.ES -> "Transmitir"
            AppLanguage.FR -> "Diffuser"
            AppLanguage.ID -> "Transmisi"
            AppLanguage.IT -> "Trasmetti"
            AppLanguage.PL -> "Transmisja"
            AppLanguage.PT -> "Transmitir"
            AppLanguage.KO -> "전송"
        }

    val castModeSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Вывод звука на ПК (Linux / Windows) или ТВ (Android TV). Телефон работает как пульт без звука."
            AppLanguage.EN -> "Output audio to PC (Linux / Windows) or TV (Android TV). Phone works as a silent remote."
            AppLanguage.ZH_TW -> "將音訊輸出至電腦（Linux / Windows）或電視（Android TV），手機作為靜音遙控器。"
            AppLanguage.JA -> "PC（Linux / Windows）やテレビ（Android TV）へ音声出力。スマホは無音リモコンとして動作します。"
            AppLanguage.DE -> "Audio auf PC (Linux / Windows) oder TV (Android TV) ausgeben. Das Telefon dient als lautlose Fernbedienung."
            AppLanguage.ES -> "Salida de audio a PC (Linux / Windows) o TV (Android TV). El teléfono funciona como mando sin sonido."
            AppLanguage.FR -> "Sortie audio vers PC (Linux / Windows) ou TV (Android TV). Le téléphone sert de télécommande silencieuse."
            AppLanguage.ID -> "Keluarkan audio ke PC (Linux / Windows) atau TV (Android TV). Ponsel berfungsi sebagai remote tanpa suara."
            AppLanguage.IT -> "Audio su PC (Linux / Windows) o TV (Android TV). Il telefono funziona come telecomando silenzioso."
            AppLanguage.PL -> "Dźwięk na PC (Linux / Windows) lub TV (Android TV). Telefon działa jako bezgłośny pilot."
            AppLanguage.PT -> "Saída de áudio para PC (Linux / Windows) ou TV (Android TV). O celular funciona como controle sem som."
            AppLanguage.KO -> "PC(Linux / Windows) 또는 TV(Android TV)로 오디오 출력. 휴대폰은 무음 리모컨으로 작동합니다."
        }

    val listenTogetherModeTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Вместе"
            AppLanguage.EN -> "Together"
            AppLanguage.ZH_TW -> "一起聽"
            AppLanguage.JA -> "一緒に"
            AppLanguage.DE -> "Gemeinsam"
            AppLanguage.ES -> "Juntos"
            AppLanguage.FR -> "Ensemble"
            AppLanguage.ID -> "Bersama"
            AppLanguage.IT -> "Insieme"
            AppLanguage.PL -> "Razem"
            AppLanguage.PT -> "Juntos"
            AppLanguage.KO -> "함께"
        }

    val listenTogetherModeSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Синхронное прослушивание музыки с друзьями в локальной сети."
            AppLanguage.EN -> "Synchronized music listening with friends on the local network."
            AppLanguage.ZH_TW -> "在區域網路中與好友同步聆聽音樂。"
            AppLanguage.JA -> "ローカルネットワーク上の友達と音楽を同期再生。"
            AppLanguage.DE -> "Synchrones Musikhören mit Freunden im lokalen Netzwerk."
            AppLanguage.ES -> "Escucha música en sincronía con amigos en la red local."
            AppLanguage.FR -> "Écoute musicale synchronisée avec vos amis sur le réseau local."
            AppLanguage.ID -> "Mendengarkan musik secara sinkron bersama teman di jaringan lokal."
            AppLanguage.IT -> "Ascolto sincronizzato con gli amici sulla rete locale."
            AppLanguage.PL -> "Synchroniczne słuchanie muzyki ze znajomymi w sieci lokalnej."
            AppLanguage.PT -> "Audição sincronizada com amigos na rede local."
            AppLanguage.KO -> "로컬 네트워크에서 친구들과 음악을 동기화하여 감상합니다."
        }

    val modeActiveBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Активно"
            AppLanguage.EN -> "Active"
            AppLanguage.ZH_TW -> "使用中"
            AppLanguage.JA -> "有効"
            AppLanguage.DE -> "Aktiv"
            AppLanguage.ES -> "Activo"
            AppLanguage.FR -> "Actif"
            AppLanguage.ID -> "Aktif"
            AppLanguage.IT -> "Attivo"
            AppLanguage.PL -> "Aktywne"
            AppLanguage.PT -> "Ativo"
            AppLanguage.KO -> "활성"
        }

    val castSheetTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Трансляция Dentarune Cast"
            AppLanguage.EN -> "Dentarune Cast"
            AppLanguage.ZH_TW -> "Dentarune Cast 投放"
            AppLanguage.JA -> "Dentarune Cast"
            AppLanguage.DE -> "Dentarune Cast"
            AppLanguage.ES -> "Dentarune Cast"
            AppLanguage.FR -> "Dentarune Cast"
            AppLanguage.ID -> "Dentarune Cast"
            AppLanguage.IT -> "Dentarune Cast"
            AppLanguage.PL -> "Dentarune Cast"
            AppLanguage.PT -> "Dentarune Cast"
            AppLanguage.KO -> "Dentarune Cast"
        }

    val castSheetSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Вывод звука, обложек и караоке-текста на ПК (Linux / Windows) или Android TV"
            AppLanguage.EN -> "Stream audio, artwork, and karaoke lyrics to PC (Linux / Windows) or Android TV"
            AppLanguage.ZH_TW -> "將音訊、封面與卡拉 OK 歌詞串流至電腦（Linux / Windows）或 Android TV"
            AppLanguage.JA -> "PC（Linux / Windows）や Android TV に音声・カバー・カラオケ歌詞を配信"
            AppLanguage.DE -> "Audio, Cover und Karaoke-Liedtexte auf PC (Linux / Windows) oder Android TV streamen"
            AppLanguage.ES -> "Transmite audio, portadas y letras karaoke a PC (Linux / Windows) o Android TV"
            AppLanguage.FR -> "Diffusez l'audio, les pochettes et les paroles karaoké sur PC (Linux / Windows) ou Android TV"
            AppLanguage.ID -> "Streaming audio, sampul, dan lirik karaoke ke PC (Linux / Windows) atau Android TV"
            AppLanguage.IT -> "Trasmetti audio, copertine e testi karaoke su PC (Linux / Windows) o Android TV"
            AppLanguage.PL -> "Przesyłaj dźwięk, okładki i teksty karaoke na PC (Linux / Windows) lub Android TV"
            AppLanguage.PT -> "Transmita áudio, capas e letras de karaokê para PC (Linux / Windows) ou Android TV"
            AppLanguage.KO -> "PC(Linux / Windows) 또는 Android TV로 오디오, 커버 및 노래방 가사 스트리밍"
        }

    val castActiveBannerTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Трансляция активна • Звук на телефоне отключён"
            AppLanguage.EN -> "Cast active • Phone speaker muted"
            AppLanguage.ZH_TW -> "投放進行中 • 手機揚聲器已靜音"
            AppLanguage.JA -> "キャスト中 • スマホのスピーカーは消音されています"
            AppLanguage.DE -> "Stream aktiv • Telefonlautsprecher stummgeschaltet"
            AppLanguage.ES -> "Transmisión activa • Altavoz del teléfono silenciado"
            AppLanguage.FR -> "Diffusion active • Haut-parleur du téléphone coupé"
            AppLanguage.ID -> "Transmisi aktif • Speaker ponsel dibisukan"
            AppLanguage.IT -> "Trasmissione attiva • Altoparlante telefono disattivato"
            AppLanguage.PL -> "Transmisja aktywna • Głośnik telefonu wyciszony"
            AppLanguage.PT -> "Transmissão ativa • Alto-falante do celular silenciado"
            AppLanguage.KO -> "전송 활성 • 휴대폰 스피커 음소거됨"
        }

    fun castConnectedToLabel(name: String, platform: String): String = when (language) {
        AppLanguage.RU -> "Подключено к $name ($platform)"
        AppLanguage.EN -> "Connected to $name ($platform)"
        AppLanguage.ZH_TW -> "已連線至 $name（$platform）"
        AppLanguage.JA -> "$name（$platform）に接続済み"
        AppLanguage.DE -> "Verbunden mit $name ($platform)"
        AppLanguage.ES -> "Conectado a $name ($platform)"
        AppLanguage.FR -> "Connecté à $name ($platform)"
        AppLanguage.ID -> "Terhubung ke $name ($platform)"
        AppLanguage.IT -> "Connesso a $name ($platform)"
        AppLanguage.PL -> "Połączono z $name ($platform)"
        AppLanguage.PT -> "Conectado a $name ($platform)"
        AppLanguage.KO -> "$name ($platform)에 연결됨"
    }

    val castVolumeLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Громкость на приёмнике"
            AppLanguage.EN -> "Receiver volume"
            AppLanguage.ZH_TW -> "接收端音量"
            AppLanguage.JA -> "受信側の音量"
            AppLanguage.DE -> "Empfänger-Lautstärke"
            AppLanguage.ES -> "Volumen del receptor"
            AppLanguage.FR -> "Volume du récepteur"
            AppLanguage.ID -> "Volume penerima"
            AppLanguage.IT -> "Volume ricevitore"
            AppLanguage.PL -> "Głośność odbiornika"
            AppLanguage.PT -> "Volume do receptor"
            AppLanguage.KO -> "수신기 볼륨"
        }

    val castDisconnectButton: String
        get() = when (language) {
            AppLanguage.RU -> "Завершить трансляцию"
            AppLanguage.EN -> "Stop casting"
            AppLanguage.ZH_TW -> "結束投放"
            AppLanguage.JA -> "キャストを終了"
            AppLanguage.DE -> "Streamen beenden"
            AppLanguage.ES -> "Detener transmisión"
            AppLanguage.FR -> "Arrêter la diffusion"
            AppLanguage.ID -> "Hentikan transmisi"
            AppLanguage.IT -> "Interrompi trasmissione"
            AppLanguage.PL -> "Zakończ transmisję"
            AppLanguage.PT -> "Encerrar transmissão"
            AppLanguage.KO -> "전송 중지"
        }

    val castDiscoveredReceiversTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Найденные ТВ и ПК в сети"
            AppLanguage.EN -> "Discovered TVs & PCs on network"
            AppLanguage.ZH_TW -> "網路上找到的電視與電腦"
            AppLanguage.JA -> "ネットワーク上のテレビ・PC"
            AppLanguage.DE -> "Gefundene TVs & PCs im Netzwerk"
            AppLanguage.ES -> "TV y PC encontrados en la red"
            AppLanguage.FR -> "TV et PC détectés sur le réseau"
            AppLanguage.ID -> "TV & PC yang ditemukan di jaringan"
            AppLanguage.IT -> "TV e PC rilevati sulla rete"
            AppLanguage.PL -> "Wykryte TV i PC w sieci"
            AppLanguage.PT -> "TVs e PCs encontrados na rede"
            AppLanguage.KO -> "네트워크에서 발견된 TV 및 PC"
        }

    val castSearchingReceiversHint: String
        get() = when (language) {
            AppLanguage.RU -> "Поиск ПК (Linux / Windows) и ТВ (Android TV) в локальной сети (UDP 43992)…"
            AppLanguage.EN -> "Scanning for PCs (Linux / Windows) and Android TVs on LAN (UDP 43992)…"
            AppLanguage.ZH_TW -> "正在區域網路（UDP 43992）搜尋電腦（Linux / Windows）與 Android TV…"
            AppLanguage.JA -> "LAN（UDP 43992）上の PC（Linux / Windows）と Android TV を検索中…"
            AppLanguage.DE -> "Suche nach PCs (Linux / Windows) und Android TVs im LAN (UDP 43992)…"
            AppLanguage.ES -> "Buscando PC (Linux / Windows) y Android TV en la red local (UDP 43992)…"
            AppLanguage.FR -> "Recherche de PC (Linux / Windows) et Android TV sur le réseau local (UDP 43992)…"
            AppLanguage.ID -> "Memindai PC (Linux / Windows) dan Android TV di LAN (UDP 43992)…"
            AppLanguage.IT -> "Ricerca di PC (Linux / Windows) e Android TV sulla rete locale (UDP 43992)…"
            AppLanguage.PL -> "Wyszukiwanie PC (Linux / Windows) i Android TV w sieci LAN (UDP 43992)…"
            AppLanguage.PT -> "Procurando PCs (Linux / Windows) e Android TVs na rede local (UDP 43992)…"
            AppLanguage.KO -> "LAN(UDP 43992)에서 PC(Linux / Windows) 및 Android TV 검색 중…"
        }

    val castOneClickButton: String
        get() = when (language) {
            AppLanguage.RU -> "Транслировать"
            AppLanguage.EN -> "Cast"
            AppLanguage.ZH_TW -> "開始投放"
            AppLanguage.JA -> "キャスト"
            AppLanguage.DE -> "Streamen"
            AppLanguage.ES -> "Transmitir"
            AppLanguage.FR -> "Diffuser"
            AppLanguage.ID -> "Transmisi"
            AppLanguage.IT -> "Trasmetti"
            AppLanguage.PL -> "Transmituj"
            AppLanguage.PT -> "Transmitir"
            AppLanguage.KO -> "전송"
        }

    val castTrustedOrGoogleBadge: String
        get() = when (language) {
            AppLanguage.RU -> "Доверенное устройство • 1 клик"
            AppLanguage.EN -> "Trusted device • 1-tap"
            AppLanguage.ZH_TW -> "受信任裝置 • 一鍵連線"
            AppLanguage.JA -> "信頼済みデバイス • ワンタップ"
            AppLanguage.DE -> "Vertrautes Gerät • 1 Klick"
            AppLanguage.ES -> "Dispositivo de confianza • 1 toque"
            AppLanguage.FR -> "Appareil de confiance • 1 clic"
            AppLanguage.ID -> "Perangkat tepercaya • 1 ketuk"
            AppLanguage.IT -> "Dispositivo attendibile • 1 tocco"
            AppLanguage.PL -> "Zaufane urządzenie • 1 kliknięcie"
            AppLanguage.PT -> "Dispositivo confiável • 1 toque"
            AppLanguage.KO -> "신뢰할 수 있는 기기 • 원탭"
        }

    val castCodeInputSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Подключение по коду с экрана ТВ или ПК"
            AppLanguage.EN -> "Connect with code from TV or PC screen"
            AppLanguage.ZH_TW -> "使用電視或電腦畫面上的代碼連線"
            AppLanguage.JA -> "テレビ・PC画面のコードで接続"
            AppLanguage.DE -> "Mit Code vom TV- oder PC-Bildschirm verbinden"
            AppLanguage.ES -> "Conectar con código de la pantalla de TV o PC"
            AppLanguage.FR -> "Se connecter avec le code affiché sur la TV ou le PC"
            AppLanguage.ID -> "Hubungkan dengan kode dari layar TV atau PC"
            AppLanguage.IT -> "Connetti con il codice dallo schermo TV o PC"
            AppLanguage.PL -> "Połącz kodem z ekranu TV lub PC"
            AppLanguage.PT -> "Conectar com código da tela da TV ou PC"
            AppLanguage.KO -> "TV 또는 PC 화면의 코드로 연결"
        }

    val castCodeInputPlaceholder: String
        get() = when (language) {
            AppLanguage.RU -> "Код с экрана ТВ или ПК (или IP:КОД)"
            AppLanguage.EN -> "Code from TV or PC screen (or IP:CODE)"
            AppLanguage.ZH_TW -> "電視或電腦畫面上的代碼（或 IP:代碼）"
            AppLanguage.JA -> "テレビ・PC画面のコード（または IP:コード）"
            AppLanguage.DE -> "Code vom TV/PC (oder IP:CODE)"
            AppLanguage.ES -> "Código de TV/PC (o IP:CÓDIGO)"
            AppLanguage.FR -> "Code de l'écran TV/PC (ou IP:CODE)"
            AppLanguage.ID -> "Kode dari layar TV/PC (atau IP:KODE)"
            AppLanguage.IT -> "Codice da TV/PC (o IP:CODICE)"
            AppLanguage.PL -> "Kod z ekranu TV/PC (lub IP:KOD)"
            AppLanguage.PT -> "Código da TV/PC (ou IP:CÓDIGO)"
            AppLanguage.KO -> "TV 또는 PC 화면 코드 (또는 IP:코드)"
        }

    val castConnectByCodeButton: String
        get() = when (language) {
            AppLanguage.RU -> "Подключить"
            AppLanguage.EN -> "Connect"
            AppLanguage.ZH_TW -> "連線"
            AppLanguage.JA -> "接続"
            AppLanguage.DE -> "Verbinden"
            AppLanguage.ES -> "Conectar"
            AppLanguage.FR -> "Connecter"
            AppLanguage.ID -> "Hubungkan"
            AppLanguage.IT -> "Connetti"
            AppLanguage.PL -> "Połącz"
            AppLanguage.PT -> "Conectar"
            AppLanguage.KO -> "연결"
        }

    val castRefreshDiscoveryButton: String
        get() = when (language) {
            AppLanguage.RU -> "Обновить список устройств"
            AppLanguage.EN -> "Refresh devices"
            AppLanguage.ZH_TW -> "重新整理裝置"
            AppLanguage.JA -> "デバイスを更新"
            AppLanguage.DE -> "Geräte aktualisieren"
            AppLanguage.ES -> "Actualizar dispositivos"
            AppLanguage.FR -> "Actualiser les appareils"
            AppLanguage.ID -> "Segarkan perangkat"
            AppLanguage.IT -> "Aggiorna dispositivi"
            AppLanguage.PL -> "Odśwież urządzenia"
            AppLanguage.PT -> "Atualizar dispositivos"
            AppLanguage.KO -> "기기 새로고침"
        }

    val castPlatformLinuxPc: String
        get() = when (language) {
            AppLanguage.RU -> "ПК Linux"
            AppLanguage.EN -> "Linux PC"
            AppLanguage.ZH_TW -> "Linux 電腦"
            AppLanguage.JA -> "Linux PC"
            AppLanguage.DE -> "Linux-PC"
            AppLanguage.ES -> "PC Linux"
            AppLanguage.FR -> "PC Linux"
            AppLanguage.ID -> "PC Linux"
            AppLanguage.IT -> "PC Linux"
            AppLanguage.PL -> "PC Linux"
            AppLanguage.PT -> "PC Linux"
            AppLanguage.KO -> "Linux PC"
        }

    val castPlatformWindowsPc: String
        get() = when (language) {
            AppLanguage.RU -> "ПК Windows"
            AppLanguage.EN -> "Windows PC"
            AppLanguage.ZH_TW -> "Windows 電腦"
            AppLanguage.JA -> "Windows PC"
            AppLanguage.DE -> "Windows-PC"
            AppLanguage.ES -> "PC Windows"
            AppLanguage.FR -> "PC Windows"
            AppLanguage.ID -> "PC Windows"
            AppLanguage.IT -> "PC Windows"
            AppLanguage.PL -> "PC Windows"
            AppLanguage.PT -> "PC Windows"
            AppLanguage.KO -> "Windows PC"
        }

    val castPlatformAndroidTv: String
        get() = when (language) {
            AppLanguage.RU -> "Android TV"
            AppLanguage.EN -> "Android TV"
            AppLanguage.ZH_TW -> "Android TV"
            AppLanguage.JA -> "Android TV"
            AppLanguage.DE -> "Android TV"
            AppLanguage.ES -> "Android TV"
            AppLanguage.FR -> "Android TV"
            AppLanguage.ID -> "Android TV"
            AppLanguage.IT -> "Android TV"
            AppLanguage.PL -> "Android TV"
            AppLanguage.PT -> "Android TV"
            AppLanguage.KO -> "Android TV"
        }

    fun notifCastStartedTitle(deviceName: String): String = when (language) {
        AppLanguage.RU -> "Трансляция на $deviceName запущена"
        AppLanguage.EN -> "Casting to $deviceName"
        AppLanguage.ZH_TW -> "已開始投放至 $deviceName"
        AppLanguage.JA -> "${deviceName} へのキャストを開始しました"
        AppLanguage.DE -> "Stream auf $deviceName gestartet"
        AppLanguage.ES -> "Transmitiendo a $deviceName"
        AppLanguage.FR -> "Diffusion sur $deviceName démarrée"
        AppLanguage.ID -> "Transmisi ke $deviceName dimulai"
        AppLanguage.IT -> "Trasmissione su $deviceName avviata"
        AppLanguage.PL -> "Rozpoczęto transmisję na $deviceName"
        AppLanguage.PT -> "Transmitindo para $deviceName"
        AppLanguage.KO -> "${deviceName}(으)로 전송 시작됨"
    }

    val notifCastStoppedTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Трансляция завершена"
            AppLanguage.EN -> "Cast session ended"
            AppLanguage.ZH_TW -> "投放已結束"
            AppLanguage.JA -> "キャストを終了しました"
            AppLanguage.DE -> "Stream beendet"
            AppLanguage.ES -> "Transmisión finalizada"
            AppLanguage.FR -> "Diffusion terminée"
            AppLanguage.ID -> "Transmisi dihentikan"
            AppLanguage.IT -> "Trasmissione terminata"
            AppLanguage.PL -> "Transmisja zakończona"
            AppLanguage.PT -> "Transmissão encerrada"
            AppLanguage.KO -> "전송 종료됨"
        }

    fun notifCastFailedTitle(reason: String): String = when (language) {
        AppLanguage.RU -> "Ошибка трансляции: $reason"
        AppLanguage.EN -> "Cast connection failed: $reason"
        AppLanguage.ZH_TW -> "投放連線失敗：$reason"
        AppLanguage.JA -> "キャスト接続エラー: $reason"
        AppLanguage.DE -> "Stream-Verbindung fehlgeschlagen: $reason"
        AppLanguage.ES -> "Error de transmisión: $reason"
        AppLanguage.FR -> "Échec de la diffusion : $reason"
        AppLanguage.ID -> "Gagal menghubungkan transmisi: $reason"
        AppLanguage.IT -> "Connessione trasmissione non riuscita: $reason"
        AppLanguage.PL -> "Błąd połączenia transmisji: $reason"
        AppLanguage.PT -> "Falha na conexão de transmissão: $reason"
        AppLanguage.KO -> "전송 연결 실패: $reason"
    }

    val qrNfcQuickConnectButton: String
        get() = when (language) {
            AppLanguage.RU -> "QR / NFC"
            AppLanguage.EN -> "QR / NFC"
            AppLanguage.ZH_TW -> "QR / NFC"
            AppLanguage.JA -> "QR / NFC"
            AppLanguage.DE -> "QR / NFC"
            AppLanguage.ES -> "QR / NFC"
            AppLanguage.FR -> "QR / NFC"
            AppLanguage.ID -> "QR / NFC"
            AppLanguage.IT -> "QR / NFC"
            AppLanguage.PL -> "QR / NFC"
            AppLanguage.PT -> "QR / NFC"
            AppLanguage.KO -> "QR / NFC"
        }

    val qrNfcDialogTitleFriend: String
        get() = when (language) {
            AppLanguage.RU -> "Быстрое добавление в друзья"
            AppLanguage.EN -> "Quick Friend Connect"
            AppLanguage.ZH_TW -> "快速加為好友"
            AppLanguage.JA -> "クイックフレンド追加"
            AppLanguage.DE -> "Schnell als Freund verbinden"
            AppLanguage.ES -> "Conexión rápida de amigos"
            AppLanguage.FR -> "Ajout rapide d'ami"
            AppLanguage.ID -> "Tambah Teman Cepat"
            AppLanguage.IT -> "Aggiunta rapida amico"
            AppLanguage.PL -> "Szybkie dodawanie znajomego"
            AppLanguage.PT -> "Conexão rápida de amigo"
            AppLanguage.KO -> "빠른 친구 추가"
        }

    val qrNfcDialogTitleRoom: String
        get() = when (language) {
            AppLanguage.RU -> "Быстрый вход в комнату"
            AppLanguage.EN -> "Quick Room Join"
            AppLanguage.ZH_TW -> "快速加入房間"
            AppLanguage.JA -> "ルームへクイック参加"
            AppLanguage.DE -> "Schneller Raumbeitritt"
            AppLanguage.ES -> "Unión rápida a la sala"
            AppLanguage.FR -> "Accès rapide à la salle"
            AppLanguage.ID -> "Gabung Ruangan Cepat"
            AppLanguage.IT -> "Accesso rapido alla stanza"
            AppLanguage.PL -> "Szybkie dołączanie do pokoju"
            AppLanguage.PT -> "Entrada rápida na sala"
            AppLanguage.KO -> "빠른 방 참여"
        }

    val qrNfcDialogTitleCast: String
        get() = when (language) {
            AppLanguage.RU -> "Быстрое подключение к экрану"
            AppLanguage.EN -> "Quick Cast Connect"
            AppLanguage.ZH_TW -> "快速投放連線"
            AppLanguage.JA -> "クイックキャスト接続"
            AppLanguage.DE -> "Schnelle Cast-Verbindung"
            AppLanguage.ES -> "Conexión rápida de transmisión"
            AppLanguage.FR -> "Connexion Cast rapide"
            AppLanguage.ID -> "Koneksi Cast Cepat"
            AppLanguage.IT -> "Connessione Cast rapida"
            AppLanguage.PL -> "Szybkie połączenie Cast"
            AppLanguage.PT -> "Conexão Cast rápida"
            AppLanguage.KO -> "빠른 캐스트 연결"
        }

    val qrNfcDialogSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Отсканируйте QR-код камерой, поднесите второй телефон с NFC или скопируйте код"
            AppLanguage.EN -> "Scan the QR code, hold another NFC phone close, or copy the code"
            AppLanguage.ZH_TW -> "掃描 QR 碼、將另一支 NFC 手機靠近，或複製代碼"
            AppLanguage.JA -> "QRコードをスキャンするか、NFC対応端末をかざすか、コードをコピーしてください"
            AppLanguage.DE -> "QR-Code scannen, zweites NFC-Telefonec-Gerät heranhalten oder Code kopieren"
            AppLanguage.ES -> "Escanea el código QR, acerca otro teléfono con NFC o copia el código"
            AppLanguage.FR -> "Scannez le QR code, approchez un téléphone NFC ou copiez le code"
            AppLanguage.ID -> "Pindai kode QR, dekatkan ponsel NFC lain, atau salin kode"
            AppLanguage.IT -> "Scansiona il codice QR, avvicina un altro telefono NFC o copia il codice"
            AppLanguage.PL -> "Zeskanuj kod QR, zbliż drugi telefon z NFC lub skopiuj kod"
            AppLanguage.PT -> "Escaneie o QR code, aproxime outro celular com NFC ou copie o código"
            AppLanguage.KO -> "QR 코드를 스캔하거나 다른 NFC 휴대폰을 가까이 대거나 코드를 복사하세요"
        }

    val qrNfcCameraScanHint: String
        get() = when (language) {
            AppLanguage.RU -> "Отсканируйте этот QR-код стандартным QR-сканером или камерой телефона — ссылка автоматически перебросит вас в приложение"
            AppLanguage.EN -> "Scan this QR code with a standard QR scanner or your phone's camera — the link will automatically open the app"
            AppLanguage.ZH_TW -> "使用標準 QR 掃描器或手機相機掃描此 QR 碼 — 連結將會自動跳轉至應用程式"
            AppLanguage.JA -> "標準のQRスキャナーまたはスマートフォンのカメラでこのQRコードをスキャンすると、リンクから自動的にアプリが開きます"
            AppLanguage.DE -> "Scanne diesen QR-Code mit einem Standard-QR-Scanner oder der Handykamera — der Link leitet dich automatisch in die App weiter"
            AppLanguage.ES -> "Escanea este código QR con un escáner estándar o la cámara del teléfono; el enlace te redirigirá automáticamente a la aplicación"
            AppLanguage.FR -> "Scannez ce QR code avec un scanner standard ou l'appareil photo du téléphone — le lien vous redirigera automatiquement vers l'application"
            AppLanguage.ID -> "Pindai kode QR ini dengan pemindai QR standar atau kamera ponsel — tautan akan otomatis membuka aplikasi"
            AppLanguage.IT -> "Scansiona questo codice QR con uno scanner QR standard o la fotocamera del telefono — il link aprirà automaticamente l'app"
            AppLanguage.PL -> "Zeskanuj ten kod QR standardowym skanerem lub aparatem telefonu — link automatycznie przekieruje Cię do aplikacji"
            AppLanguage.PT -> "Escaneie este código QR com um leitor padrão ou com a câmera do celular — o link abrirá o aplicativo automaticamente"
            AppLanguage.KO -> "표준 QR 스캐너나 휴대폰 카메라로 이 QR 코드를 스캔하면 링크가 자동으로 앱으로 연결됩니다"
        }

    val quickConnectStandardCameraHint: String
        get() = qrNfcCameraScanHint

    val qrNfcActiveStatus: String
        get() = when (language) {
            AppLanguage.RU -> "NFC активен: поднесите другой телефон или NFC-метку"
            AppLanguage.EN -> "NFC active: hold another phone or NFC tag close"
            AppLanguage.ZH_TW -> "NFC 已啟用：請將另一支手機或 NFC 標籤靠近"
            AppLanguage.JA -> "NFC待機中：別の端末またはNFCタグをかざしてください"
            AppLanguage.DE -> "NFC aktiv: anderes Telefon oder NFC-Tag heranhalten"
            AppLanguage.ES -> "NFC activo: acerca otro teléfono o etiqueta NFC"
            AppLanguage.FR -> "NFC actif : approchez un autre téléphone ou tag NFC"
            AppLanguage.ID -> "NFC aktif: dekatkan ponsel lain atau tag NFC"
            AppLanguage.IT -> "NFC attivo: avvicina un altro telefono o tag NFC"
            AppLanguage.PL -> "NFC aktywne: zbliż drugi telefon lub tag NFC"
            AppLanguage.PT -> "NFC ativo: aproxime outro celular ou tag NFC"
            AppLanguage.KO -> "NFC 활성: 다른 휴대폰이나 NFC 태그를 가까이 대세요"
        }

    val qrNfcUnavailableStatus: String
        get() = when (language) {
            AppLanguage.RU -> "NFC выключен или недоступен — используйте QR-код или текстовый код"
            AppLanguage.EN -> "NFC is off or unavailable — use the QR code or text code"
            AppLanguage.ZH_TW -> "NFC 未開啟或不支援 — 請使用 QR 碼或文字代碼"
            AppLanguage.JA -> "NFCがオフまたは非対応です — QRコードまたはコードをご利用ください"
            AppLanguage.DE -> "NFC aus oder nicht verfügbar — nutze QR-Code oder Textcode"
            AppLanguage.ES -> "NFC apagado o no disponible — usa el código QR o el código de texto"
            AppLanguage.FR -> "NFC désactivé ou indisponible — utilisez le QR code ou le code texte"
            AppLanguage.ID -> "NFC mati atau tidak tersedia — gunakan kode QR atau kode teks"
            AppLanguage.IT -> "NFC spento o non disponibile — usa il codice QR o il codice di testo"
            AppLanguage.PL -> "NFC wyłączone lub niedostępne — użyj kodu QR lub kodu tekstowego"
            AppLanguage.PT -> "NFC desligado ou indisponível — use o QR code ou o código de texto"
            AppLanguage.KO -> "NFC가 꺼져 있거나 지원되지 않음 — QR 코드 또는 텍스트 코드를 사용하세요"
        }

    val qrNfcReaderModeStatus: String
        get() = when (language) {
            AppLanguage.RU -> "Режим считывания NFC: поднесите телефон или NFC-метку"
            AppLanguage.EN -> "NFC reader mode: hold phone or NFC tag close"
            AppLanguage.ZH_TW -> "NFC 讀取模式：請靠近手機或 NFC 標籤"
            AppLanguage.JA -> "NFC読み取りモード：端末またはNFCタグをかざしてください"
            AppLanguage.DE -> "NFC-Lesemodus: Smartphone oder NFC-Tag heranhalten"
            AppLanguage.ES -> "Modo lectura NFC: acerca un teléfono o etiqueta NFC"
            AppLanguage.FR -> "Mode lecture NFC : approchez un téléphone ou tag NFC"
            AppLanguage.ID -> "Mode pembaca NFC: dekatkan ponsel atau tag NFC"
            AppLanguage.IT -> "Modalità lettura NFC: avvicina un telefono o tag NFC"
            AppLanguage.PL -> "Tryb odczytu NFC: zbliż telefon lub tag NFC"
            AppLanguage.PT -> "Modo leitor NFC: aproxime celular ou tag NFC"
            AppLanguage.KO -> "NFC 읽기 모드: 휴대폰이나 NFC 태그를 가까이 대세요"
        }

    val qrNfcReceiveOrReadToggle: String
        get() = when (language) {
            AppLanguage.RU -> "Принять по NFC / Считать с другого телефона"
            AppLanguage.EN -> "Receive via NFC / Read from another phone"
            AppLanguage.ZH_TW -> "透過 NFC 接收 / 讀取其他手機"
            AppLanguage.JA -> "NFCで受信 / 別の端末から読み取る"
            AppLanguage.DE -> "Über NFC empfangen / Von anderem Smartphone lesen"
            AppLanguage.ES -> "Recibir por NFC / Leer de otro teléfono"
            AppLanguage.FR -> "Recevoir via NFC / Lire depuis un autre téléphone"
            AppLanguage.ID -> "Terima via NFC / Baca dari ponsel lain"
            AppLanguage.IT -> "Ricevi via NFC / Leggi da un altro telefono"
            AppLanguage.PL -> "Odbierz przez NFC / Odczytaj z innego telefonu"
            AppLanguage.PT -> "Receber via NFC / Ler de outro celular"
            AppLanguage.KO -> "NFC로 받기 / 다른 휴대폰에서 읽기"
        }

    val qrNfcWriteTagToggle: String
        get() = when (language) {
            AppLanguage.RU -> "Записать ссылку на NFC-метку при касании"
            AppLanguage.EN -> "Write connection link to NFC tag on tap"
            AppLanguage.ZH_TW -> "感應時將連線連結寫入 NFC 標籤"
            AppLanguage.JA -> "タッチ時にNFCタグへ接続リンクを書き込む"
            AppLanguage.DE -> "Verbindungslink beim Berühren auf NFC-Tag schreiben"
            AppLanguage.ES -> "Escribir enlace de conexión en etiqueta NFC al tocar"
            AppLanguage.FR -> "Écrire le lien de connexion sur le tag NFC au contact"
            AppLanguage.ID -> "Tulis tautan koneksi ke tag NFC saat disentuh"
            AppLanguage.IT -> "Scrivi link di connessione sul tag NFC al tocco"
            AppLanguage.PL -> "Zapisz link połączenia na tagu NFC po zbliżeniu"
            AppLanguage.PT -> "Gravar link de conexão na tag NFC ao aproximar"
            AppLanguage.KO -> "태그 접촉 시 NFC 태그에 연결 링크 쓰기"
        }

    val qrNfcWriteSuccessToast: String
        get() = when (language) {
            AppLanguage.RU -> "Ссылка подключения записана на NFC-метку"
            AppLanguage.EN -> "Connection link written to NFC tag"
            AppLanguage.ZH_TW -> "已將連線連結寫入 NFC 標籤"
            AppLanguage.JA -> "NFCタグへ接続リンクを書き込みました"
            AppLanguage.DE -> "Verbindungslink auf NFC-Tag geschrieben"
            AppLanguage.ES -> "Enlace de conexión escrito en la etiqueta NFC"
            AppLanguage.FR -> "Lien de connexion écrit sur le tag NFC"
            AppLanguage.ID -> "Tautan koneksi berhasil ditulis ke tag NFC"
            AppLanguage.IT -> "Link di connessione scritto sul tag NFC"
            AppLanguage.PL -> "Zapisano link połączenia na tagu NFC"
            AppLanguage.PT -> "Link de conexão gravado na tag NFC"
            AppLanguage.KO -> "NFC 태그에 연결 링크가 기록되었습니다"
        }

    val qrNfcScanOrPasteButton: String
        get() = when (language) {
            AppLanguage.RU -> "Сканировать QR / Вставить ссылку подключения"
            AppLanguage.EN -> "Scan QR / Paste connection link"
            AppLanguage.ZH_TW -> "掃描 QR / 貼上連線連結"
            AppLanguage.JA -> "QRをスキャン / 接続リンクを貼り付け"
            AppLanguage.DE -> "QR scannen / Verbindungslink einfügen"
            AppLanguage.ES -> "Escanear QR / Pegar enlace de conexión"
            AppLanguage.FR -> "Scanner QR / Coller le lien de connexion"
            AppLanguage.ID -> "Pindai QR / Tempel tautan koneksi"
            AppLanguage.IT -> "Scansiona QR / Incolla link di connessione"
            AppLanguage.PL -> "Skanuj QR / Wklej link połączenia"
            AppLanguage.PT -> "Escanear QR / Colar link de conexão"
            AppLanguage.KO -> "QR 스캔 / 연결 링크 붙여넣기"
        }

    val qrNfcPasteFromClipboardButton: String
        get() = when (language) {
            AppLanguage.RU -> "Вставить из буфера обмена"
            AppLanguage.EN -> "Paste from clipboard"
            AppLanguage.ZH_TW -> "從剪貼簿貼上"
            AppLanguage.JA -> "クリップボードから貼り付け"
            AppLanguage.DE -> "Aus Zwischenablage einfügen"
            AppLanguage.ES -> "Pegar desde el portapapeles"
            AppLanguage.FR -> "Coller depuis le presse-papiers"
            AppLanguage.ID -> "Tempel dari papan klip"
            AppLanguage.IT -> "Incolla dagli appunti"
            AppLanguage.PL -> "Wklej ze schowka"
            AppLanguage.PT -> "Colar da área de transferência"
            AppLanguage.KO -> "클립보드에서 붙여넣기"
        }

    val qrNfcInvalidClipboardToast: String
        get() = when (language) {
            AppLanguage.RU -> "В буфере обмена нет кода или ссылки dentarune://connect"
            AppLanguage.EN -> "Clipboard does not contain a valid code or dentarune://connect link"
            AppLanguage.ZH_TW -> "剪貼簿中沒有有效的代碼或 dentarune://connect 連結"
            AppLanguage.JA -> "クリップボードに有効なコードまたは dentarune://connect リンクがありません"
            AppLanguage.DE -> "Zwischenablage enthält keinen gültigen Code oder dentarune://connect-Link"
            AppLanguage.ES -> "El portapapeles no contiene un código o enlace dentarune://connect válido"
            AppLanguage.FR -> "Le presse-papiers ne contient pas de code ou lien dentarune://connect valide"
            AppLanguage.ID -> "Papan klip tidak berisi kode atau tautan dentarune://connect yang valid"
            AppLanguage.IT -> "Gli appunti non contengono un codice o link dentarune://connect valido"
            AppLanguage.PL -> "Schowek nie zawiera prawidłowego kodu ani linku dentarune://connect"
            AppLanguage.PT -> "A área de transferência não contém um código ou link dentarune://connect válido"
            AppLanguage.KO -> "클립보드에 유효한 코드나 dentarune://connect 링크가 없습니다"
        }

    val driveSetupGuideTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Пошаговая инструкция подключения"
            AppLanguage.EN -> "Step-by-Step Connection Guide"
            AppLanguage.ZH_TW -> "逐步連線教學指南"
            AppLanguage.JA -> "ステップバイステップ接続ガイド"
            AppLanguage.DE -> "Schritt-für-Schritt-Verbindungsanleitung"
            AppLanguage.ES -> "Guía de conexión paso a paso"
            AppLanguage.FR -> "Guide de connexion étape par étape"
            AppLanguage.ID -> "Panduan Koneksi Langkah demi Langkah"
            AppLanguage.IT -> "Guida alla connessione passo dopo passo"
            AppLanguage.PL -> "Instrukcja połączenia krok po kroku"
            AppLanguage.PT -> "Guia de conexão passo a passo"
            AppLanguage.KO -> "단계별 연결 가이드"
        }

    val driveMethodATitle: String
        get() = when (language) {
            AppLanguage.RU -> "Подключение через Google OAuth 2.0 Playground"
            AppLanguage.EN -> "Connect via Google OAuth 2.0 Playground"
            AppLanguage.ZH_TW -> "透過 Google OAuth 2.0 Playground 連線"
            AppLanguage.JA -> "Google OAuth 2.0 Playground で接続"
            AppLanguage.DE -> "Verbindung über Google OAuth 2.0 Playground"
            AppLanguage.ES -> "Conexión mediante Google OAuth 2.0 Playground"
            AppLanguage.FR -> "Connexion via Google OAuth 2.0 Playground"
            AppLanguage.ID -> "Hubungkan melalui Google OAuth 2.0 Playground"
            AppLanguage.IT -> "Connessione tramite Google OAuth 2.0 Playground"
            AppLanguage.PL -> "Połączenie przez Google OAuth 2.0 Playground"
            AppLanguage.PT -> "Conexão via Google OAuth 2.0 Playground"
            AppLanguage.KO -> "Google OAuth 2.0 Playground로 연결"
        }

    val driveMethodAStep1Button: String
        get() = when (language) {
            AppLanguage.RU -> "Открыть Google OAuth 2.0 Playground"
            AppLanguage.EN -> "Open Google OAuth 2.0 Playground"
            AppLanguage.ZH_TW -> "開啟 Google OAuth 2.0 Playground"
            AppLanguage.JA -> "Google OAuth 2.0 Playground を開く"
            AppLanguage.DE -> "Google OAuth 2.0 Playground öffnen"
            AppLanguage.ES -> "Abrir Google OAuth 2.0 Playground"
            AppLanguage.FR -> "Ouvrir Google OAuth 2.0 Playground"
            AppLanguage.ID -> "Buka Google OAuth 2.0 Playground"
            AppLanguage.IT -> "Apri Google OAuth 2.0 Playground"
            AppLanguage.PL -> "Otwórz Google OAuth 2.0 Playground"
            AppLanguage.PT -> "Abrir Google OAuth 2.0 Playground"
            AppLanguage.KO -> "Google OAuth 2.0 Playground 열기"
        }

    val driveMethodAStep2Text: String
        get() = when (language) {
            AppLanguage.RU -> "2. Нажмите синюю кнопку «Authorize APIs» и войдите в свой Google-аккаунт."
            AppLanguage.EN -> "2. Tap the blue \"Authorize APIs\" button and sign in to your Google account."
            AppLanguage.ZH_TW -> "2. 點擊藍色「Authorize APIs」按鈕並登入您的 Google 帳戶。"
            AppLanguage.JA -> "2. 青い「Authorize APIs」ボタンを押し、Googleアカウントにログインします。"
            AppLanguage.DE -> "2. Tippe auf den blauen Button „Authorize APIs“ und melde dich in deinem Google-Konto an."
            AppLanguage.ES -> "2. Pulsa el botón azul «Authorize APIs» e inicia sesión en tu cuenta de Google."
            AppLanguage.FR -> "2. Appuyez sur le bouton bleu « Authorize APIs » et connectez-vous à votre compte Google."
            AppLanguage.ID -> "2. Ketuk tombol biru \"Authorize APIs\" dan masuk ke akun Google Anda."
            AppLanguage.IT -> "2. Tocca il pulsante blu «Authorize APIs» e accedi al tuo account Google."
            AppLanguage.PL -> "2. Kliknij niebieski przycisk „Authorize APIs” i zaloguj się na swoje konto Google."
            AppLanguage.PT -> "2. Toque no botão azul «Authorize APIs» e entre na sua conta do Google."
            AppLanguage.KO -> "2. 파란색 'Authorize APIs' 버튼을 누르고 Google 계정에 로그인하세요."
        }

    val driveMethodAStep3Text: String
        get() = when (language) {
            AppLanguage.RU -> "3. Нажмите «Exchange authorization code for tokens» и скопируйте «Access token» (ya29...)."
            AppLanguage.EN -> "3. Tap \"Exchange authorization code for tokens\" and copy the \"Access token\" (ya29...)."
            AppLanguage.ZH_TW -> "3. 點擊「Exchange authorization code for tokens」並複製「Access token」（ya29...）。"
            AppLanguage.JA -> "3.「Exchange authorization code for tokens」を押し、「Access token」（ya29...）をコピーします。"
            AppLanguage.DE -> "3. Tippe auf „Exchange authorization code for tokens“ und kopiere das Feld „Access token“ (ya29...)."
            AppLanguage.ES -> "3. Pulsa «Exchange authorization code for tokens» y copia el «Access token» (ya29...)."
            AppLanguage.FR -> "3. Appuyez sur « Exchange authorization code for tokens » et copiez le champ « Access token » (ya29...)."
            AppLanguage.ID -> "3. Ketuk \"Exchange authorization code for tokens\" lalu salin \"Access token\" (ya29...)."
            AppLanguage.IT -> "3. Tocca «Exchange authorization code for tokens» e copia «Access token» (ya29...)."
            AppLanguage.PL -> "3. Kliknij „Exchange authorization code for tokens” i skopiuj „Access token” (ya29...)."
            AppLanguage.PT -> "3. Toque em «Exchange authorization code for tokens» e copie o «Access token» (ya29...)."
            AppLanguage.KO -> "3. 'Exchange authorization code for tokens'를 누르고 'Access token'(ya29...)을 복사하세요."
        }

    val driveMethodAPasteAndConnectButton: String
        get() = when (language) {
            AppLanguage.RU -> "Вставить токен из буфера и подключить"
            AppLanguage.EN -> "Paste token from clipboard & connect"
            AppLanguage.ZH_TW -> "從剪貼簿貼上權杖並連線"
            AppLanguage.JA -> "クリップボードからトークンを貼り付けて接続"
            AppLanguage.DE -> "Token aus Zwischenablage einfügen & verbinden"
            AppLanguage.ES -> "Pegar token del portapapeles y conectar"
            AppLanguage.FR -> "Coller le jeton du presse-papiers et connecter"
            AppLanguage.ID -> "Tempel token dari papan klip & hubungkan"
            AppLanguage.IT -> "Incolla token dagli appunti e connetti"
            AppLanguage.PL -> "Wklej token ze schowka i połącz"
            AppLanguage.PT -> "Colar token da área de transferência e conectar"
            AppLanguage.KO -> "클립보드에서 토큰 붙여넣기 및 연결"
        }

    val driveMethodBTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Способ Б: Постоянный вход через свой OAuth Client ID"
            AppLanguage.EN -> "Method B: Permanent sign-in via your own OAuth Client ID"
            AppLanguage.ZH_TW -> "方式 B：透過自訂 OAuth Client ID 永久登入"
            AppLanguage.JA -> "方法 B：独自の OAuth Client ID による常時ログイン"
            AppLanguage.DE -> "Methode B: Dauerhafte Anmeldung über eigene OAuth Client ID"
            AppLanguage.ES -> "Método B: Inicio de sesión permanente con tu propio OAuth Client ID"
            AppLanguage.FR -> "Méthode B : Connexion permanente via votre propre OAuth Client ID"
            AppLanguage.ID -> "Metode B: Masuk permanen menggunakan OAuth Client ID sendiri"
            AppLanguage.IT -> "Metodo B: Accesso permanente tramite il tuo OAuth Client ID"
            AppLanguage.PL -> "Sposób B: Stałe logowanie przez własny OAuth Client ID"
            AppLanguage.PT -> "Método B: Login permanente com seu próprio OAuth Client ID"
            AppLanguage.KO -> "방법 B: 자체 OAuth Client ID로 영구 로그인"
        }

    val driveMethodBStep1Link: String
        get() = when (language) {
            AppLanguage.RU -> "1. Включить Google Drive API в Google Cloud Console"
            AppLanguage.EN -> "1. Enable Google Drive API in Google Cloud Console"
            AppLanguage.ZH_TW -> "1. 在 Google Cloud Console 啟用 Google Drive API"
            AppLanguage.JA -> "1. Google Cloud Console で Google Drive API を有効化"
            AppLanguage.DE -> "1. Google Drive API in der Google Cloud Console aktivieren"
            AppLanguage.ES -> "1. Habilitar Google Drive API en Google Cloud Console"
            AppLanguage.FR -> "1. Activer l'API Google Drive dans Google Cloud Console"
            AppLanguage.ID -> "1. Aktifkan Google Drive API di Google Cloud Console"
            AppLanguage.IT -> "1. Abilita Google Drive API in Google Cloud Console"
            AppLanguage.PL -> "1. Włącz Google Drive API w Google Cloud Console"
            AppLanguage.PT -> "1. Ativar a API do Google Drive no Google Cloud Console"
            AppLanguage.KO -> "1. Google Cloud Console에서 Google Drive API 사용 설정"
        }

    val driveMethodBStep2Link: String
        get() = when (language) {
            AppLanguage.RU -> "2. Создать OAuth 2.0 Client ID в разделе Credentials"
            AppLanguage.EN -> "2. Create OAuth 2.0 Client ID in Credentials"
            AppLanguage.ZH_TW -> "2. 在憑證（Credentials）頁面建立 OAuth 2.0 Client ID"
            AppLanguage.JA -> "2. 認証情報（Credentials）で OAuth 2.0 クライアントIDを作成"
            AppLanguage.DE -> "2. OAuth 2.0 Client-ID unter „Anmeldedaten“ erstellen"
            AppLanguage.ES -> "2. Crear ID de cliente OAuth 2.0 en Credenciales"
            AppLanguage.FR -> "2. Créer un ID client OAuth 2.0 dans Identifiants"
            AppLanguage.ID -> "2. Buat OAuth 2.0 Client ID di menu Credentials"
            AppLanguage.IT -> "2. Crea OAuth 2.0 Client ID nella sezione Credenziali"
            AppLanguage.PL -> "2. Utwórz OAuth 2.0 Client ID w sekcji Dane logowania"
            AppLanguage.PT -> "2. Criar ID do cliente OAuth 2.0 em Credenciais"
            AppLanguage.KO -> "2. 사용자 인증 정보(Credentials)에서 OAuth 2.0 클라이언트 ID 만들기"
        }

    val driveMethodBStep3Text: String
        get() = when (language) {
            AppLanguage.RU -> "Выберите тип «Web application» (или «Desktop app»), скопируйте полученный Client ID вида xxx.apps.googleusercontent.com в поле ниже и нажмите «Войти через Google»."
            AppLanguage.EN -> "Select \"Web application\" (or \"Desktop app\"), paste the generated Client ID (xxx.apps.googleusercontent.com) below, and tap \"Sign in with Google\"."
            AppLanguage.ZH_TW -> "選擇「Web application」（或「Desktop app」），將產生的 Client ID（xxx.apps.googleusercontent.com）貼到下方欄位，再點擊「透過 Google 登入」。"
            AppLanguage.JA -> "種類で「Web application」（または「Desktop app」）を選び、発行されたクライアントID（xxx.apps.googleusercontent.com）を下に入力して「Googleでログイン」を押してください。"
            AppLanguage.DE -> "Wähle „Web application“ (oder „Desktop app“), füge die Client-ID (xxx.apps.googleusercontent.com) unten ein und tippe auf „Über Google anmelden“."
            AppLanguage.ES -> "Elige «Web application» (o «Desktop app»), pega el Client ID (xxx.apps.googleusercontent.com) abajo y pulsa «Iniciar sesión con Google»."
            AppLanguage.FR -> "Choisissez « Web application » (ou « Desktop app »), collez le Client ID (xxx.apps.googleusercontent.com) ci-dessous et appuyez sur « Se connecter avec Google »."
            AppLanguage.ID -> "Pilih \"Web application\" (atau \"Desktop app\"), tempel Client ID (xxx.apps.googleusercontent.com) di bawah, lalu ketuk \"Masuk dengan Google\"."
            AppLanguage.IT -> "Scegli «Web application» (o «Desktop app»), incolla il Client ID (xxx.apps.googleusercontent.com) qui sotto e tocca «Accedi con Google»."
            AppLanguage.PL -> "Wybierz typ „Web application” (lub „Desktop app”), wklej uzyskany Client ID (xxx.apps.googleusercontent.com) poniżej i kliknij „Zaloguj się przez Google”."
            AppLanguage.PT -> "Escolha «Web application» (ou «Desktop app»), cole o Client ID (xxx.apps.googleusercontent.com) abaixo e toque em «Entrar com o Google»."
            AppLanguage.KO -> "유형으로 'Web application'(또는 'Desktop app')을 선택하고 생성된 클라이언트 ID(xxx.apps.googleusercontent.com)를 아래에 붙여넣은 뒤 'Google로 로그인'을 탭하세요."
        }

    val driveSyncMemoTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Как работает синхронизация"
            AppLanguage.EN -> "How synchronization works"
            AppLanguage.ZH_TW -> "同步運作方式"
            AppLanguage.JA -> "同期の仕組み"
            AppLanguage.DE -> "So funktioniert die Synchronisierung"
            AppLanguage.ES -> "Cómo funciona la sincronización"
            AppLanguage.FR -> "Comment fonctionne la synchronisation"
            AppLanguage.ID -> "Cara kerja sinkronisasi"
            AppLanguage.IT -> "Come funziona la sincronizzazione"
            AppLanguage.PL -> "Jak działa synchronizacja"
            AppLanguage.PT -> "Como funciona a sincronização"
            AppLanguage.KO -> "동기화 작동 방식"
        }

    val driveSyncMemoBullet1: String
        get() = when (language) {
            AppLanguage.RU -> "• Плеер работает только с отдельной папкой «Dentarune Music» на вашем Google Диске и не запрашивает доступ к вашим личным документам или фото."
            AppLanguage.EN -> "• The player works exclusively with a dedicated \"Dentarune Music\" folder on your Google Drive and never accesses your personal documents or photos."
            AppLanguage.ZH_TW -> "• 播放器僅存取您 Google 雲端硬碟中的專用資料夾「Dentarune Music」，絕不會讀取您的個人文件或相片。"
            AppLanguage.JA -> "• プレーヤーは Google ドライブ内の専用フォルダ「Dentarune Music」のみを使用し、個人の書類や写真には一切アクセスしません。"
            AppLanguage.DE -> "• Der Player arbeitet ausschließlich mit dem eigenen Ordner „Dentarune Music“ auf deinem Google Drive und greift nicht auf private Dokumente oder Fotos zu."
            AppLanguage.ES -> "• El reproductor trabaja únicamente con la carpeta «Dentarune Music» en tu Google Drive y no accede a tus documentos ni fotos personales."
            AppLanguage.FR -> "• Le lecteur utilise uniquement un dossier dédié « Dentarune Music » sur votre Google Drive et n'accède jamais à vos documents ou photos personnels."
            AppLanguage.ID -> "• Pemutar hanya bekerja pada folder khusus \"Dentarune Music\" di Google Drive Anda tanpa mengakses dokumen atau foto pribadi Anda."
            AppLanguage.IT -> "• Il lettore utilizza esclusivamente una cartella dedicata «Dentarune Music» sul tuo Google Drive e non accede a documenti o foto personali."
            AppLanguage.PL -> "• Odtwarzacz korzysta wyłącznie z wydzielonego folderu „Dentarune Music” na Twoim Dysku Google i nie ma dostępu do prywatnych dokumentów ani zdjęć."
            AppLanguage.PT -> "• O reprodutor utiliza apenas uma pasta dedicada «Dentarune Music» no seu Google Drive e não acessa seus documentos ou fotos pessoais."
            AppLanguage.KO -> "• 플레이어는 Google 드라이브의 전용 'Dentarune Music' 폴더만 사용하며 개인 문서나 사진에는 접근하지 않습니다."
        }

    val driveSyncMemoBullet2: String
        get() = when (language) {
            AppLanguage.RU -> "• Выберите нужные альбомы и синглы ниже и нажмите «Синхронизировать выбранные релизы» — треки раскладываются по иерархии <Исполнитель> / <Альбом> или <Песня> - Single."
            AppLanguage.EN -> "• Select albums and singles below and tap \"Sync selected releases now\" — tracks are organized under <Artist> / <Album> or <Song> - Single."
            AppLanguage.ZH_TW -> "• 在下方選擇專輯與單曲並點擊「立即同步已選作品」— 曲目將依「<藝人> / <專輯>」或「<歌曲> - Single」階層整理。"
            AppLanguage.JA -> "• 下のリストからアルバムやシングルを選択して「選択したリリースを今すぐ同期」を押すと、<アーティスト> / <アルバム> または <曲名> - Single の階層で保存されます。"
            AppLanguage.DE -> "• Wähle unten Alben und Singles aus und tippe auf „Ausgewählte Releases jetzt synchronisieren“ — Titel werden unter <Interpret> / <Album> oder <Song> - Single abgelegt."
            AppLanguage.ES -> "• Selecciona álbumes y sencillos abajo y pulsa «Sincronizar lanzamientos seleccionados» — las pistas se guardan en <Artista> / <Álbum> o <Canción> - Single."
            AppLanguage.FR -> "• Sélectionnez des albums et singles ci-dessous et appuyez sur « Synchroniser les sorties sélectionnées » — les titres sont rangés sous <Artiste> / <Album> ou <Chanson> - Single."
            AppLanguage.ID -> "• Pilih album dan single di bawah lalu ketuk \"Sinkronkan rilisan terpilih sekarang\" — lagu disimpan dalam <Artis> / <Album> atau <Lagu> - Single."
            AppLanguage.IT -> "• Seleziona album e singoli qui sotto e tocca «Sincronizza uscite selezionate» — i brani vengono organizzati in <Artista> / <Album> o <Brano> - Single."
            AppLanguage.PL -> "• Wybierz albumy i single poniżej oraz kliknij „Synchronizuj wybrane wydania” — utwory trafią do <Wykonawca> / <Album> lub <Utwór> - Single."
            AppLanguage.PT -> "• Selecione álbuns e singles abaixo e toque em «Sincronizar lançamentos selecionados» — as faixas são organizadas em <Artista> / <Álbum> ou <Música> - Single."
            AppLanguage.KO -> "• 아래에서 앨범과 싱글을 선택하고 '선택한 릴리스 지금 동기화'를 누르면 <아티스트> / <앨범> 또는 <곡명> - Single 폴더 구조로 저장됩니다."
        }

    val driveSyncMemoBullet3: String
        get() = when (language) {
            AppLanguage.RU -> "• Чтобы скачать треки с Google Диска на это устройство, нажмите «Облачная медиатека Google Диска»."
            AppLanguage.EN -> "• To download tracks from Google Drive onto this device, tap \"Google Drive Cloud Library\"."
            AppLanguage.ZH_TW -> "• 若要將 Google 雲端硬碟上的曲目下載至此裝置，請點擊「Google 雲端硬碟音樂庫」。"
            AppLanguage.JA -> "• Google ドライブからこの端末へ曲をダウンロードするには、「Google ドライブのクラウドライブラリ」を開いてください。"
            AppLanguage.DE -> "• Um Titel von Google Drive auf dieses Gerät herunterzuladen, tippe auf „Google Drive Cloud-Mediathek“."
            AppLanguage.ES -> "• Para descargar pistas desde Google Drive a este dispositivo, pulsa «Biblioteca en la nube de Google Drive»."
            AppLanguage.FR -> "• Pour télécharger des titres depuis Google Drive sur cet appareil, appuyez sur « Bibliothèque cloud Google Drive »."
            AppLanguage.ID -> "• Untuk mengunduh lagu dari Google Drive ke perangkat ini, ketuk \"Pustaka Cloud Google Drive\"."
            AppLanguage.IT -> "• Per scaricare brani da Google Drive su questo dispositivo, tocca «Libreria cloud di Google Drive»."
            AppLanguage.PL -> "• Aby pobrać utwory z Dysku Google na to urządzenie, kliknij „Biblioteka w chmurze Dysku Google”."
            AppLanguage.PT -> "• Para baixar faixas do Google Drive para este dispositivo, toque em «Biblioteca na nuvem do Google Drive»."
            AppLanguage.KO -> "• Google 드라이브의 곡을 이 기기로 다운로드하려면 'Google 드라이브 클라우드 라이브러리'를 탭하세요."
        }

    val avatarCropDialogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Обрезка фото профиля"
            AppLanguage.EN -> "Crop Profile Photo"
            AppLanguage.ZH_TW -> "裁切個人檔案頭像"
            AppLanguage.JA -> "プロフィール写真の切り抜き"
            AppLanguage.DE -> "Profilbild zuschneiden"
            AppLanguage.ES -> "Recortar foto de perfil"
            AppLanguage.FR -> "Recadrer la photo de profil"
            AppLanguage.ID -> "Potong Foto Profil"
            AppLanguage.IT -> "Ritaglia foto profilo"
            AppLanguage.PL -> "Przytnij zdjęcie profilowe"
            AppLanguage.PT -> "Cortar foto do perfil"
            AppLanguage.KO -> "프로필 사진 자르기"
        }

    val avatarCropDialogSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Перемещайте и масштабируйте фото внутри видимой области"
            AppLanguage.EN -> "Drag and zoom the photo inside the visible frame"
            AppLanguage.ZH_TW -> "在可見框線內拖曳並縮放相片"
            AppLanguage.JA -> "枠内で写真をドラッグ・拡大縮小して調整してください"
            AppLanguage.DE -> "Verschiebe und zoome das Foto innerhalb des sichtbaren Rahmens"
            AppLanguage.ES -> "Arrastra y acerca la foto dentro del marco visible"
            AppLanguage.FR -> "Déplacez et zoomez la photo dans le cadre visible"
            AppLanguage.ID -> "Geser dan perbesar foto di dalam bingkai yang terlihat"
            AppLanguage.IT -> "Trascina e ingrandisci la foto all'interno della cornice visibile"
            AppLanguage.PL -> "Przesuwaj i powiększaj zdjęcie wewnątrz widocznej ramki"
            AppLanguage.PT -> "Arraste e amplie a foto dentro da moldura visível"
            AppLanguage.KO -> "표시된 프레임 안에서 사진을 드래그하고 확대/축소하세요"
        }

    val avatarCropZoomLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Масштаб"
            AppLanguage.EN -> "Zoom"
            AppLanguage.ZH_TW -> "縮放"
            AppLanguage.JA -> "ズーム"
            AppLanguage.DE -> "Zoom"
            AppLanguage.ES -> "Zoom"
            AppLanguage.FR -> "Zoom"
            AppLanguage.ID -> "Perbesar"
            AppLanguage.IT -> "Zoom"
            AppLanguage.PL -> "Powiększenie"
            AppLanguage.PT -> "Zoom"
            AppLanguage.KO -> "확대/축소"
        }

    val avatarCropRotateButton: String
        get() = when (language) {
            AppLanguage.RU -> "Повернуть 90°"
            AppLanguage.EN -> "Rotate 90°"
            AppLanguage.ZH_TW -> "旋轉 90°"
            AppLanguage.JA -> "90°回転"
            AppLanguage.DE -> "90° drehen"
            AppLanguage.ES -> "Girar 90°"
            AppLanguage.FR -> "Pivoter 90°"
            AppLanguage.ID -> "Putar 90°"
            AppLanguage.IT -> "Ruota 90°"
            AppLanguage.PL -> "Obróć o 90°"
            AppLanguage.PT -> "Girar 90°"
            AppLanguage.KO -> "90° 회전"
        }

    val avatarCropResetButton: String
        get() = when (language) {
            AppLanguage.RU -> "Сбросить"
            AppLanguage.EN -> "Reset"
            AppLanguage.ZH_TW -> "重設"
            AppLanguage.JA -> "リセット"
            AppLanguage.DE -> "Zurücksetzen"
            AppLanguage.ES -> "Restablecer"
            AppLanguage.FR -> "Réinitialiser"
            AppLanguage.ID -> "Atur ulang"
            AppLanguage.IT -> "Reimposta"
            AppLanguage.PL -> "Resetuj"
            AppLanguage.PT -> "Redefinir"
            AppLanguage.KO -> "초기화"
        }

    val avatarCropConfirmButton: String
        get() = when (language) {
            AppLanguage.RU -> "Сохранить фото"
            AppLanguage.EN -> "Save photo"
            AppLanguage.ZH_TW -> "儲存頭像"
            AppLanguage.JA -> "写真を保存"
            AppLanguage.DE -> "Foto speichern"
            AppLanguage.ES -> "Guardar foto"
            AppLanguage.FR -> "Enregistrer la photo"
            AppLanguage.ID -> "Simpan foto"
            AppLanguage.IT -> "Salva foto"
            AppLanguage.PL -> "Zapisz zdjęcie"
            AppLanguage.PT -> "Salvar foto"
            AppLanguage.KO -> "사진 저장"
        }

    val statsIncludePartialPlaysLabel: String
        get() = when (language) {
            AppLanguage.RU -> "Отображать треки, прослушанные < 80%"
            AppLanguage.EN -> "Show tracks played < 80%"
            AppLanguage.ZH_TW -> "顯示播放未滿 80% 的曲目"
            AppLanguage.JA -> "再生時間が80%未満の曲も表示"
            AppLanguage.DE -> "Titel anzeigen, die < 80 % gehört wurden"
            AppLanguage.ES -> "Mostrar pistas reproducidas < 80%"
            AppLanguage.FR -> "Afficher les titres écoutés à < 80 %"
            AppLanguage.ID -> "Tampilkan lagu yang diputar < 80%"
            AppLanguage.IT -> "Mostra brani ascoltati per < 80%"
            AppLanguage.PL -> "Pokaż utwory przesłuchane w < 80%"
            AppLanguage.PT -> "Mostrar faixas ouvidas < 80%"
            AppLanguage.KO -> "80% 미만 재생된 곡도 표시"
        }

    val driveReleasesSectionTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Альбомы и синглы для синхронизации"
            AppLanguage.EN -> "Albums & Singles to sync"
            AppLanguage.ZH_TW -> "要同步的專輯與單曲"
            AppLanguage.JA -> "同期するアルバム・シングル"
            AppLanguage.DE -> "Alben & Singles synchronisieren"
            AppLanguage.ES -> "Álbumes y sencillos para sincronizar"
            AppLanguage.FR -> "Albums et singles à synchroniser"
            AppLanguage.ID -> "Album & Single untuk disinkronkan"
            AppLanguage.IT -> "Album e singoli da sincronizzare"
            AppLanguage.PL -> "Albumy i single do synchronizacji"
            AppLanguage.PT -> "Álbuns e singles para sincronizar"
            AppLanguage.KO -> "동기화할 앨범 및 싱글"
        }

    val driveNoIncludedReleasesHint: String
        get() = when (language) {
            AppLanguage.RU -> "Включите хотя бы одну локальную папку с музыкой, чтобы появились альбомы и синглы для синхронизации."
            AppLanguage.EN -> "Enable at least one local music folder to show albums and singles available for sync."
            AppLanguage.ZH_TW -> "請先啟用至少一個本機音樂資料夾，以顯示可同步的專輯與單曲。"
            AppLanguage.JA -> "同期可能なアルバムやシングルを表示するには、ローカル音楽フォルダを1つ以上有効にしてください。"
            AppLanguage.DE -> "Aktiviere mindestens einen lokalen Musikordner, um Alben und Singles zur Synchronisierung anzuzeigen."
            AppLanguage.ES -> "Activa al menos una carpeta local de música para ver los álbumes y sencillos disponibles."
            AppLanguage.FR -> "Activez au moins un dossier musical local pour afficher les albums et singles à synchroniser."
            AppLanguage.ID -> "Aktifkan minimal satu folder musik lokal untuk menampilkan album dan single."
            AppLanguage.IT -> "Abilita almeno una cartella musicale locale per mostrare album e singoli."
            AppLanguage.PL -> "Włącz przynajmniej jeden lokalny folder muzyczny, aby zobaczyć albumy i single."
            AppLanguage.PT -> "Ative primeiro pelo menos uma pasta de música local para exibir álbuns e singles."
            AppLanguage.KO -> "동기화할 앨범과 싱글을 표시하려면 로컬 음악 폴더를 하나 이상 활성화하세요."
        }

    val driveNoMatchingFilterHint: String
        get() = when (language) {
            AppLanguage.RU -> "Нет релизов по выбранному фильтру."
            AppLanguage.EN -> "No releases match the selected filter."
            AppLanguage.ZH_TW -> "沒有符合所選篩選條件的作品。"
            AppLanguage.JA -> "選択したフィルターに一致するリリースはありません。"
            AppLanguage.DE -> "Keine Veröffentlichungen für diesen Filter gefunden."
            AppLanguage.ES -> "No hay lanzamientos para el filtro seleccionado."
            AppLanguage.FR -> "Aucune sortie ne correspond au filtre sélectionné."
            AppLanguage.ID -> "Tidak ada rilisan yang cocok dengan filter."
            AppLanguage.IT -> "Nessuna uscita corrisponde al filtro selezionato."
            AppLanguage.PL -> "Brak wydań dla wybranego filtra."
            AppLanguage.PT -> "Nenhum lançamento corresponde ao filtro selecionado."
            AppLanguage.KO -> "선택한 필터에 맞는 릴리스가 없습니다."
        }

    val driveDownloadWholeReleaseButton: String
        get() = when (language) {
            AppLanguage.RU -> "Скачать весь релиз"
            AppLanguage.EN -> "Download whole release"
            AppLanguage.ZH_TW -> "下載整張作品"
            AppLanguage.JA -> "リリース全体をダウンロード"
            AppLanguage.DE -> "Gesamten Release laden"
            AppLanguage.ES -> "Descargar todo el lanzamiento"
            AppLanguage.FR -> "Télécharger toute la sortie"
            AppLanguage.ID -> "Unduh seluruh rilisan"
            AppLanguage.IT -> "Scarica l'intera uscita"
            AppLanguage.PL -> "Pobierz całe wydanie"
            AppLanguage.PT -> "Baixar todo o lançamento"
            AppLanguage.KO -> "전체 릴리스 다운로드"
        }

    val volumeNormalizationTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Нормализация громкости"
            AppLanguage.EN -> "Volume normalization"
            AppLanguage.ZH_TW -> "音量標準化"
            AppLanguage.JA -> "音量の均一化"
            AppLanguage.DE -> "Lautstärke-Normalisierung"
            AppLanguage.ES -> "Normalización de volumen"
            AppLanguage.FR -> "Normalisation du volume"
            AppLanguage.ID -> "Normalisasi volume"
            AppLanguage.IT -> "Normalizzazione del volume"
            AppLanguage.PL -> "Normalizacja głośności"
            AppLanguage.PT -> "Normalização de volume"
            AppLanguage.KO -> "음량 정규화"
        }

    val volumeNormalizationSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выравнивание громкости треков (ReplayGain и адаптивный лимитер)"
            AppLanguage.EN -> "Balance loudness across tracks using ReplayGain & adaptive limiter"
            AppLanguage.ZH_TW -> "透過 ReplayGain 與自動限幅器平衡各曲目音量"
            AppLanguage.JA -> "ReplayGainとリミッターで曲ごとの音量を均一にします"
            AppLanguage.DE -> "Lautstärke zwischen Titeln mit ReplayGain & Limiter ausgleichen"
            AppLanguage.ES -> "Equilibra el volumen entre pistas con ReplayGain y limitador"
            AppLanguage.FR -> "Équilibre le volume des titres via ReplayGain et limiteur adaptatif"
            AppLanguage.ID -> "Seimbangkan keras suara antar lagu dengan ReplayGain & limiter"
            AppLanguage.IT -> "Bilancia il volume tra i brani con ReplayGain e limitatore"
            AppLanguage.PL -> "Wyrównuj głośność utworów przez ReplayGain i limiter"
            AppLanguage.PT -> "Equilibra o volume entre faixas com ReplayGain e limitador"
            AppLanguage.KO -> "ReplayGain과 리미터로 트랙 간 음량을 균일하게 맞춥니다"
        }

    val volumeNormPresetQuiet: String
        get() = when (language) {
            AppLanguage.RU -> "Тихо (-18 LUFS)"
            AppLanguage.EN -> "Quiet (-18 LUFS)"
            AppLanguage.ZH_TW -> "柔和 (-18 LUFS)"
            AppLanguage.JA -> "控えめ (-18 LUFS)"
            AppLanguage.DE -> "Leise (-18 LUFS)"
            AppLanguage.ES -> "Suave (-18 LUFS)"
            AppLanguage.FR -> "Doux (-18 LUFS)"
            AppLanguage.ID -> "Pelan (-18 LUFS)"
            AppLanguage.IT -> "Leggero (-18 LUFS)"
            AppLanguage.PL -> "Cicho (-18 LUFS)"
            AppLanguage.PT -> "Suave (-18 LUFS)"
            AppLanguage.KO -> "조용함 (-18 LUFS)"
        }

    val volumeNormPresetNormal: String
        get() = when (language) {
            AppLanguage.RU -> "Обычная (-14 LUFS)"
            AppLanguage.EN -> "Normal (-14 LUFS)"
            AppLanguage.ZH_TW -> "標準 (-14 LUFS)"
            AppLanguage.JA -> "標準 (-14 LUFS)"
            AppLanguage.DE -> "Normal (-14 LUFS)"
            AppLanguage.ES -> "Normal (-14 LUFS)"
            AppLanguage.FR -> "Normal (-14 LUFS)"
            AppLanguage.ID -> "Normal (-14 LUFS)"
            AppLanguage.IT -> "Normale (-14 LUFS)"
            AppLanguage.PL -> "Normalna (-14 LUFS)"
            AppLanguage.PT -> "Normal (-14 LUFS)"
            AppLanguage.KO -> "보통 (-14 LUFS)"
        }

    val volumeNormPresetLoud: String
        get() = when (language) {
            AppLanguage.RU -> "Громко (-11 LUFS)"
            AppLanguage.EN -> "Loud (-11 LUFS)"
            AppLanguage.ZH_TW -> "響亮 (-11 LUFS)"
            AppLanguage.JA -> "大きめ (-11 LUFS)"
            AppLanguage.DE -> "Laut (-11 LUFS)"
            AppLanguage.ES -> "Fuerte (-11 LUFS)"
            AppLanguage.FR -> "Fort (-11 LUFS)"
            AppLanguage.ID -> "Keras (-11 LUFS)"
            AppLanguage.IT -> "Forte (-11 LUFS)"
            AppLanguage.PL -> "Głośno (-11 LUFS)"
            AppLanguage.PT -> "Alto (-11 LUFS)"
            AppLanguage.KO -> "크게 (-11 LUFS)"
        }

    val volumeNormStatusOff: String
        get() = when (language) {
            AppLanguage.RU -> "Выкл"
            AppLanguage.EN -> "Off"
            AppLanguage.ZH_TW -> "關閉"
            AppLanguage.JA -> "オフ"
            AppLanguage.DE -> "Aus"
            AppLanguage.ES -> "No"
            AppLanguage.FR -> "Désactivé"
            AppLanguage.ID -> "Mati"
            AppLanguage.IT -> "No"
            AppLanguage.PL -> "Wył."
            AppLanguage.PT -> "Desligado"
            AppLanguage.KO -> "꺼짐"
        }

    val settingsCategoriesSubtitle: String
        get() = when (language) {
            AppLanguage.RU -> "Выберите категорию настроек"
            AppLanguage.EN -> "Choose a settings category"
            AppLanguage.ZH_TW -> "選擇設定類別"
            AppLanguage.JA -> "設定カテゴリーを選択"
            AppLanguage.DE -> "Einstellungskategorie wählen"
            AppLanguage.ES -> "Elige una categoría de ajustes"
            AppLanguage.FR -> "Choisissez une catégorie de paramètres"
            AppLanguage.ID -> "Pilih kategori pengaturan"
            AppLanguage.IT -> "Scegli una categoria di impostazioni"
            AppLanguage.PL -> "Wybierz kategorię ustawień"
            AppLanguage.PT -> "Escolha uma categoria de configurações"
            AppLanguage.KO -> "설정 카테고리를 선택하세요"
        }

    val lanCreateRoomDialogTitle: String
        get() = when (language) {
            AppLanguage.RU -> "Параметры комнаты"
            AppLanguage.EN -> "Room settings"
            AppLanguage.ZH_TW -> "房間設定"
            AppLanguage.JA -> "ルーム設定"
            AppLanguage.DE -> "Raumeinstellungen"
            AppLanguage.ES -> "Ajustes de la sala"
            AppLanguage.FR -> "Paramètres du salon"
            AppLanguage.ID -> "Pengaturan ruang"
            AppLanguage.IT -> "Impostazioni stanza"
            AppLanguage.PL -> "Ustawienia pokoju"
            AppLanguage.PT -> "Configurações da sala"
            AppLanguage.KO -> "방 설정"
        }

    val lanCodeRowLabel: String
        get() = when (language) {
            AppLanguage.RU -> "LAN код"
            AppLanguage.EN -> "LAN code"
            AppLanguage.ZH_TW -> "LAN 代碼"
            AppLanguage.JA -> "LANコード"
            AppLanguage.DE -> "LAN-Code"
            AppLanguage.ES -> "Código LAN"
            AppLanguage.FR -> "Code LAN"
            AppLanguage.ID -> "Kode LAN"
            AppLanguage.IT -> "Codice LAN"
            AppLanguage.PL -> "Kod LAN"
            AppLanguage.PT -> "Código LAN"
            AppLanguage.KO -> "LAN 코드"
        }

    val lanCopiedToast: String
        get() = when (language) {
            AppLanguage.RU -> "Скопировано в буфер обмена"
            AppLanguage.EN -> "Copied to clipboard"
            AppLanguage.ZH_TW -> "已複製到剪貼簿"
            AppLanguage.JA -> "クリップボードにコピーしました"
            AppLanguage.DE -> "In die Zwischenablage kopiert"
            AppLanguage.ES -> "Copiado al portapapeles"
            AppLanguage.FR -> "Copié dans le presse-papiers"
            AppLanguage.ID -> "Disalin ke papan klip"
            AppLanguage.IT -> "Copiato negli appunti"
            AppLanguage.PL -> "Skopiowano do schowka"
            AppLanguage.PT -> "Copiado para a área de transferência"
            AppLanguage.KO -> "클립보드에 복사되었습니다"
        }
}

private val ruPlurals = object {
    val tracks = PluralForms(one = "%1\$d трек", few = "%1\$d трека", many = "%1\$d треков", other = "%1\$d трека")
    val albums = PluralForms(one = "%1\$d альбом", few = "%1\$d альбома", many = "%1\$d альбомов", other = "%1\$d альбома")
    val artists = PluralForms(one = "%1\$d исполнитель", few = "%1\$d исполнителя", many = "%1\$d исполнителей", other = "%1\$d исполнителя")
    val playlists = PluralForms(one = "%1\$d плейлист", few = "%1\$d плейлиста", many = "%1\$d плейлистов", other = "%1\$d плейлиста")
    val folders = PluralForms(one = "%1\$d папка", few = "%1\$d папки", many = "%1\$d папок", other = "%1\$d папки")
    val seconds = PluralForms(one = "%1\$d секунда", few = "%1\$d секунды", many = "%1\$d секунд", other = "%1\$d секунды")
    val minutes = PluralForms(one = "%1\$d минута", few = "%1\$d минуты", many = "%1\$d минут", other = "%1\$d минуты")
    val hours = PluralForms(one = "%1\$d час", few = "%1\$d часа", many = "%1\$d часов", other = "%1\$d часа")
    val days = PluralForms(one = "%1\$d день", few = "%1\$d дня", many = "%1\$d дней", other = "%1\$d дня")
    val files = PluralForms(one = "%1\$d файл", few = "%1\$d файла", many = "%1\$d файлов", other = "%1\$d файла")
    val peers = PluralForms(one = "%1\$d участник", few = "%1\$d участника", many = "%1\$d участников", other = "%1\$d участника")
    val plays = PluralForms(one = "%1\$d прослушивание", few = "%1\$d прослушивания", many = "%1\$d прослушиваний", other = "%1\$d прослушивания")
    val lyrics = PluralForms(one = "%1\$d сохранённый текст", few = "%1\$d сохранённых текста", many = "%1\$d сохранённых текстов", other = "%1\$d сохранённых текста")
}

private val plPlurals = object {
    val tracks = PluralForms(one = "%1\$d utwór", few = "%1\$d utwory", many = "%1\$d utworów", other = "%1\$d utworu")
    val albums = PluralForms(one = "%1\$d album", few = "%1\$d albumy", many = "%1\$d albumów", other = "%1\$d albumu")
    val artists = PluralForms(one = "%1\$d wykonawca", few = "%1\$d wykonawców", many = "%1\$d wykonawców", other = "%1\$d wykonawcy")
    val playlists = PluralForms(one = "%1\$d playlista", few = "%1\$d playlisty", many = "%1\$d playlist", other = "%1\$d playlisty")
    val folders = PluralForms(one = "%1\$d folder", few = "%1\$d foldery", many = "%1\$d folderów", other = "%1\$d folderu")
    val seconds = PluralForms(one = "%1\$d sekunda", few = "%1\$d sekundy", many = "%1\$d sekund", other = "%1\$d sekundy")
    val minutes = PluralForms(one = "%1\$d minuta", few = "%1\$d minuty", many = "%1\$d minut", other = "%1\$d minuty")
    val hours = PluralForms(one = "%1\$d godzina", few = "%1\$d godziny", many = "%1\$d godzin", other = "%1\$d godziny")
    val days = PluralForms(one = "%1\$d dzień", few = "%1\$d dni", many = "%1\$d dni", other = "%1\$d dnia")
    val files = PluralForms(one = "%1\$d plik", few = "%1\$d pliki", many = "%1\$d plików", other = "%1\$d pliku")
    val peers = PluralForms(one = "%1\$d uczestnik", few = "%1\$d uczestników", many = "%1\$d uczestników", other = "%1\$d uczestnika")
    val plays = PluralForms(one = "%1\$d odtworzenie", few = "%1\$d odtworzenia", many = "%1\$d odtworzeń", other = "%1\$d odtworzenia")
    val lyrics = PluralForms(one = "%1\$d zapisany tekst", few = "%1\$d zapisane teksty", many = "%1\$d zapisanych tekstów", other = "%1\$d zapisanego tekstu")
}

fun stringsForLanguage(lang: AppLanguage): AppStrings = when (lang) {
    AppLanguage.RU -> AppStrings(
        language = lang,
        appTitle = "Музыка",
        shuffleMusic = "Перемешать",
        listenTogether = "Вместе",
        searchPlaceholder = "Поиск треков, альбомов, исполнителей…",
        settingsTitle = "Настройки",
        settingsSubtitle = "Медиатека, сортировка, офлайн-тексты и кэш",
        statsTitle = "Статистика прослушиваний",
        statsSubtitle = "Время прослушивания, топ треков, исполнителей и альбомов",
        lyricsPreloadTitle = "Тексты песен",
        lyricsClearCacheButton = "Удалить тексты",
        queueLabel = "Очередь",
        lyricsLabel = "Текст песни",
        syncedBadge = "Синхронизирован",
        unsyncedBadge = "Обычный текст",
        addToPlaylistTitle = "Добавить в плейлист",
        createNewPlaylist = "Создать новый плейлист",
        alreadyInPlaylist = "Уже в плейлисте",
        removeFromPlaylist = "Удалить из плейлиста",
        skipDuplicatesWarningTitle = "Обнаружены дубликаты",
        skipDuplicatesAction = "Пропустить дубликаты",
        cancelAction = "Отмена",
        selectAll = "Выбрать все",
        reset = "Сбросить",
        tracksPlurals = ruPlurals.tracks,
        albumsPlurals = ruPlurals.albums,
        artistsPlurals = ruPlurals.artists,
        playlistsPlurals = ruPlurals.playlists,
        secondsPlurals = ruPlurals.seconds,
        minutesPlurals = ruPlurals.minutes,
        daysPlurals = ruPlurals.days,
        filesPlurals = ruPlurals.files,
        peersPlurals = ruPlurals.peers
    )

    AppLanguage.EN -> AppStrings(
        language = lang,
        appTitle = "Music",
        shuffleMusic = "Shuffle",
        listenTogether = "LAN Jam",
        searchPlaceholder = "Search tracks, albums, artists…",
        settingsTitle = "Settings",
        settingsSubtitle = "Library, sorting, offline lyrics & cache",
        statsTitle = "Listening Statistics",
        statsSubtitle = "Listening time, top tracks, artists & albums by period",
        lyricsPreloadTitle = "Song Lyrics",
        lyricsClearCacheButton = "Delete Saved Lyrics",
        queueLabel = "Queue",
        lyricsLabel = "Lyrics",
        syncedBadge = "Synced",
        unsyncedBadge = "Plain Lyrics",
        addToPlaylistTitle = "Add to Playlist",
        createNewPlaylist = "Create New Playlist",
        alreadyInPlaylist = "Already in playlist",
        removeFromPlaylist = "Remove from playlist",
        skipDuplicatesWarningTitle = "Duplicate Tracks Detected",
        skipDuplicatesAction = "Skip duplicates",
        cancelAction = "Cancel",
        selectAll = "Select All",
        reset = "Reset",
        tracksPlurals = PluralForms(one = "%1\$d track", other = "%1\$d tracks"),
        albumsPlurals = PluralForms(one = "%1\$d album", other = "%1\$d albums"),
        artistsPlurals = PluralForms(one = "%1\$d artist", other = "%1\$d artists"),
        playlistsPlurals = PluralForms(one = "%1\$d playlist", other = "%1\$d playlists"),
        secondsPlurals = PluralForms(one = "%1\$d sec", other = "%1\$d sec"),
        minutesPlurals = PluralForms(one = "%1\$d min", other = "%1\$d min"),
        daysPlurals = PluralForms(one = "%1\$d day", other = "%1\$d days"),
        filesPlurals = PluralForms(one = "%1\$d file", other = "%1\$d files"),
        peersPlurals = PluralForms(one = "%1\$d peer", other = "%1\$d peers")
    )

    AppLanguage.ZH_TW -> AppStrings(
        language = lang,
        appTitle = "音樂",
        shuffleMusic = "隨機播放",
        listenTogether = "一起聽",
        searchPlaceholder = "搜尋曲目、專輯、演出者…",
        settingsTitle = "設定",
        settingsSubtitle = "媒體庫、排序、離線歌詞與快取",
        statsTitle = "聆聽統計",
        statsSubtitle = "依時段統計聆聽時間、熱門曲目、演出者與專輯",
        lyricsPreloadTitle = "歌曲歌詞",
        lyricsClearCacheButton = "刪除已存歌詞",
        queueLabel = "播放佇列",
        lyricsLabel = "歌詞",
        syncedBadge = "已同步",
        unsyncedBadge = "一般歌詞",
        addToPlaylistTitle = "加入播放清單",
        createNewPlaylist = "建立新播放清單",
        alreadyInPlaylist = "已在播放清單中",
        removeFromPlaylist = "從播放清單移除",
        skipDuplicatesWarningTitle = "偵測到重複曲目",
        skipDuplicatesAction = "略過重複項目",
        cancelAction = "取消",
        selectAll = "全選",
        reset = "重設",
        tracksPlurals = PluralForms(other = "%1\$d 首曲目"),
        albumsPlurals = PluralForms(other = "%1\$d 張專輯"),
        artistsPlurals = PluralForms(other = "%1\$d 位演出者"),
        playlistsPlurals = PluralForms(other = "%1\$d 個播放清單"),
        secondsPlurals = PluralForms(other = "%1\$d 秒"),
        minutesPlurals = PluralForms(other = "%1\$d 分鐘"),
        daysPlurals = PluralForms(other = "%1\$d 天"),
        filesPlurals = PluralForms(other = "%1\$d 個檔案"),
        peersPlurals = PluralForms(other = "%1\$d 位成員")
    )

    AppLanguage.JA -> AppStrings(
        language = lang,
        appTitle = "ミュージック",
        shuffleMusic = "シャッフル",
        listenTogether = "一緒聴き",
        searchPlaceholder = "曲、アルバム、アーティストを検索…",
        settingsTitle = "設定",
        settingsSubtitle = "ライブラリ、並び替え、オフライン歌詞とキャッシュ",
        statsTitle = "再生統計",
        statsSubtitle = "期間別の再生時間、人気曲、アーティスト、アルバム",
        lyricsPreloadTitle = "曲の歌詞",
        lyricsClearCacheButton = "保存済み歌詞を削除",
        queueLabel = "再生キュー",
        lyricsLabel = "歌詞",
        syncedBadge = "同期歌詞",
        unsyncedBadge = "通常歌詞",
        addToPlaylistTitle = "プレイリストに追加",
        createNewPlaylist = "新規プレイリスト作成",
        alreadyInPlaylist = "追加済み",
        removeFromPlaylist = "プレイリストから削除",
        skipDuplicatesWarningTitle = "重複曲が検出されました",
        skipDuplicatesAction = "重複をスキップ",
        cancelAction = "キャンセル",
        selectAll = "すべて選択",
        reset = "リセット",
        tracksPlurals = PluralForms(other = "%1\$d 曲"),
        albumsPlurals = PluralForms(other = "%1\$d アルバム"),
        artistsPlurals = PluralForms(other = "%1\$d アーティスト"),
        playlistsPlurals = PluralForms(other = "%1\$d プレイリスト"),
        secondsPlurals = PluralForms(other = "%1\$d 秒"),
        minutesPlurals = PluralForms(other = "%1\$d 分"),
        daysPlurals = PluralForms(other = "%1\$d 日間"),
        filesPlurals = PluralForms(other = "%1\$d ファイル"),
        peersPlurals = PluralForms(other = "%1\$d 人参加中")
    )

    AppLanguage.DE -> AppStrings(
        language = lang,
        appTitle = "Musik",
        shuffleMusic = "Zufall",
        listenTogether = "Zusammen",
        searchPlaceholder = "Titel, Alben, Künstler suchen…",
        settingsTitle = "Einstellungen",
        settingsSubtitle = "Mediathek, Sortierung, Offline-Liedtexte & Cache",
        statsTitle = "Hörstatistiken",
        statsSubtitle = "Hörzeit, Top-Titel, Künstler & Alben nach Zeitraum",
        lyricsPreloadTitle = "Liedtexte",
        lyricsClearCacheButton = "Gespeicherte Texte löschen",
        queueLabel = "Warteschlange",
        lyricsLabel = "Songtext",
        syncedBadge = "Synchronisiert",
        unsyncedBadge = "Standardtext",
        addToPlaylistTitle = "Zur Playlist hinzufügen",
        createNewPlaylist = "Neue Playlist erstellen",
        alreadyInPlaylist = "Bereits enthalten",
        removeFromPlaylist = "Aus Playlist entfernen",
        skipDuplicatesWarningTitle = "Duplikate in Playlist erkannt",
        skipDuplicatesAction = "Duplikate überspringen",
        cancelAction = "Abbrechen",
        selectAll = "Alle auswählen",
        reset = "Zurücksetzen",
        tracksPlurals = PluralForms(one = "%1\$d Titel", other = "%1\$d Titel"),
        albumsPlurals = PluralForms(one = "%1\$d Album", other = "%1\$d Alben"),
        artistsPlurals = PluralForms(one = "%1\$d Künstler", other = "%1\$d Künstler"),
        playlistsPlurals = PluralForms(one = "%1\$d Playlist", other = "%1\$d Playlists"),
        secondsPlurals = PluralForms(one = "%1\$d Sek.", other = "%1\$d Sek."),
        minutesPlurals = PluralForms(one = "%1\$d Min.", other = "%1\$d Min."),
        daysPlurals = PluralForms(one = "%1\$d Tag", other = "%1\$d Tage"),
        filesPlurals = PluralForms(one = "%1\$d Datei", other = "%1\$d Dateien"),
        peersPlurals = PluralForms(one = "%1\$d Teilnehmer", other = "%1\$d Teilnehmer")
    )

    AppLanguage.ES -> AppStrings(
        language = lang,
        appTitle = "Música",
        shuffleMusic = "Aleatorio",
        listenTogether = "Escuchar juntos",
        searchPlaceholder = "Buscar canciones, álbumes, artistas…",
        settingsTitle = "Ajustes",
        settingsSubtitle = "Biblioteca, orden, letras offline y caché",
        statsTitle = "Estadísticas de escucha",
        statsSubtitle = "Tiempo, top canciones, artistas y álbumes por periodo",
        lyricsPreloadTitle = "Letras de canciones",
        lyricsClearCacheButton = "Eliminar letras guardadas",
        queueLabel = "Cola",
        lyricsLabel = "Letra",
        syncedBadge = "Sincronizada",
        unsyncedBadge = "Letra sin sincronizar",
        addToPlaylistTitle = "Añadir a lista",
        createNewPlaylist = "Crear nueva lista",
        alreadyInPlaylist = "Ya en la lista",
        removeFromPlaylist = "Quitar de la lista",
        skipDuplicatesWarningTitle = "Pistas duplicadas detectadas",
        skipDuplicatesAction = "Omitir duplicadas",
        cancelAction = "Cancelar",
        selectAll = "Seleccionar todo",
        reset = "Restablecer",
        tracksPlurals = PluralForms(one = "%1\$d pista", many = "%1\$d de pistas", other = "%1\$d pistas"),
        albumsPlurals = PluralForms(one = "%1\$d álbum", many = "%1\$d de álbumes", other = "%1\$d álbumes"),
        artistsPlurals = PluralForms(one = "%1\$d artista", many = "%1\$d de artistas", other = "%1\$d artistas"),
        playlistsPlurals = PluralForms(one = "%1\$d lista", many = "%1\$d de listas", other = "%1\$d listas"),
        secondsPlurals = PluralForms(one = "%1\$d s", many = "%1\$d s", other = "%1\$d s"),
        minutesPlurals = PluralForms(one = "%1\$d min", many = "%1\$d min", other = "%1\$d min"),
        daysPlurals = PluralForms(one = "%1\$d día", many = "%1\$d de días", other = "%1\$d días"),
        filesPlurals = PluralForms(one = "%1\$d archivo", many = "%1\$d de archivos", other = "%1\$d archivos"),
        peersPlurals = PluralForms(one = "%1\$d participante", many = "%1\$d de participantes", other = "%1\$d participantes")
    )

    AppLanguage.FR -> AppStrings(
        language = lang,
        appTitle = "Musique",
        shuffleMusic = "Aléatoire",
        listenTogether = "Écouter ensemble",
        searchPlaceholder = "Rechercher titres, albums, artistes…",
        settingsTitle = "Paramètres",
        settingsSubtitle = "Bibliothèque, tri, paroles hors-ligne et cache",
        statsTitle = "Statistiques d'écoute",
        statsSubtitle = "Durée, top titres, artistes et albums par période",
        lyricsPreloadTitle = "Paroles des chansons",
        lyricsClearCacheButton = "Supprimer les paroles",
        queueLabel = "File d'attente",
        lyricsLabel = "Paroles",
        syncedBadge = "Synchronisées",
        unsyncedBadge = "Paroles simples",
        addToPlaylistTitle = "Ajouter à la playlist",
        createNewPlaylist = "Créer une nouvelle playlist",
        alreadyInPlaylist = "Déjà dans la playlist",
        removeFromPlaylist = "Retirer de la playlist",
        skipDuplicatesWarningTitle = "Doublons détectés dans la playlist",
        skipDuplicatesAction = "Ignorer les doublons",
        cancelAction = "Annuler",
        selectAll = "Tout sélectionner",
        reset = "Réinitialiser",
        tracksPlurals = PluralForms(one = "%1\$d titre", many = "%1\$d de titres", other = "%1\$d titres"),
        albumsPlurals = PluralForms(one = "%1\$d album", many = "%1\$d d'albums", other = "%1\$d albums"),
        artistsPlurals = PluralForms(one = "%1\$d artiste", many = "%1\$d d'artistes", other = "%1\$d artistes"),
        playlistsPlurals = PluralForms(one = "%1\$d playlist", many = "%1\$d de playlists", other = "%1\$d playlists"),
        secondsPlurals = PluralForms(one = "%1\$d s", many = "%1\$d s", other = "%1\$d s"),
        minutesPlurals = PluralForms(one = "%1\$d min", many = "%1\$d min", other = "%1\$d min"),
        daysPlurals = PluralForms(one = "%1\$d jour", many = "%1\$d de jours", other = "%1\$d jours"),
        filesPlurals = PluralForms(one = "%1\$d fichier", many = "%1\$d de fichiers", other = "%1\$d fichiers"),
        peersPlurals = PluralForms(one = "%1\$d participant", many = "%1\$d de participants", other = "%1\$d participants")
    )

    AppLanguage.ID -> AppStrings(
        language = lang,
        appTitle = "Musik",
        shuffleMusic = "Acak",
        listenTogether = "Dengar Bareng",
        searchPlaceholder = "Cari lagu, album, artis…",
        settingsTitle = "Pengaturan",
        settingsSubtitle = "Pustaka, urutan, lirik offline & cache",
        statsTitle = "Statistik Mendengarkan",
        statsSubtitle = "Waktu dengar, top lagu, artis & album per periode",
        lyricsPreloadTitle = "Lirik Lagu",
        lyricsClearCacheButton = "Hapus Lirik Tersimpan",
        queueLabel = "Antrean",
        lyricsLabel = "Lirik",
        syncedBadge = "Tersinkronisasi",
        unsyncedBadge = "Lirik Standar",
        addToPlaylistTitle = "Tambah ke Playlist",
        createNewPlaylist = "Buat Playlist Baru",
        alreadyInPlaylist = "Sudah ada di playlist",
        removeFromPlaylist = "Hapus dari playlist",
        skipDuplicatesWarningTitle = "Lagu Duplikat Ditemukan",
        skipDuplicatesAction = "Lewati yang sudah ada",
        cancelAction = "Batal",
        selectAll = "Pilih Semua",
        reset = "Atur Ulang",
        tracksPlurals = PluralForms(other = "%1\$d lagu"),
        albumsPlurals = PluralForms(other = "%1\$d album"),
        artistsPlurals = PluralForms(other = "%1\$d artis"),
        playlistsPlurals = PluralForms(other = "%1\$d playlist"),
        secondsPlurals = PluralForms(other = "%1\$d dtk"),
        minutesPlurals = PluralForms(other = "%1\$d mnt"),
        daysPlurals = PluralForms(other = "%1\$d hari"),
        filesPlurals = PluralForms(other = "%1\$d file"),
        peersPlurals = PluralForms(other = "%1\$d peserta")
    )

    AppLanguage.IT -> AppStrings(
        language = lang,
        appTitle = "Musica",
        shuffleMusic = "Casuale",
        listenTogether = "Ascolta insieme",
        searchPlaceholder = "Cerca brani, album, artisti…",
        settingsTitle = "Impostazioni",
        settingsSubtitle = "Libreria, ordinamento, testi offline e cache",
        statsTitle = "Statistiche di ascolto",
        statsSubtitle = "Tempo, top brani, artisti e album per periodo",
        lyricsPreloadTitle = "Testi dei brani",
        lyricsClearCacheButton = "Elimina testi salvati",
        queueLabel = "Coda",
        lyricsLabel = "Testo",
        syncedBadge = "Sincronizzato",
        unsyncedBadge = "Testo semplice",
        addToPlaylistTitle = "Aggiungi a playlist",
        createNewPlaylist = "Crea nuova playlist",
        alreadyInPlaylist = "Già nella playlist",
        removeFromPlaylist = "Rimuovi dalla playlist",
        skipDuplicatesWarningTitle = "Brani duplicati rilevati",
        skipDuplicatesAction = "Salta duplicati",
        cancelAction = "Annulla",
        selectAll = "Seleziona tutto",
        reset = "Ripristina",
        tracksPlurals = PluralForms(one = "%1\$d brano", many = "%1\$d di brani", other = "%1\$d brani"),
        albumsPlurals = PluralForms(one = "%1\$d album", many = "%1\$d di album", other = "%1\$d album"),
        artistsPlurals = PluralForms(one = "%1\$d artista", many = "%1\$d di artisti", other = "%1\$d artisti"),
        playlistsPlurals = PluralForms(one = "%1\$d playlist", many = "%1\$d di playlist", other = "%1\$d playlist"),
        secondsPlurals = PluralForms(one = "%1\$d s", many = "%1\$d s", other = "%1\$d s"),
        minutesPlurals = PluralForms(one = "%1\$d min", many = "%1\$d min", other = "%1\$d min"),
        daysPlurals = PluralForms(one = "%1\$d giorno", many = "%1\$d di giorni", other = "%1\$d giorni"),
        filesPlurals = PluralForms(one = "%1\$d file", many = "%1\$d di file", other = "%1\$d file"),
        peersPlurals = PluralForms(one = "%1\$d partecipante", many = "%1\$d di partecipanti", other = "%1\$d partecipanti")
    )

    AppLanguage.PL -> AppStrings(
        language = lang,
        appTitle = "Muzyka",
        shuffleMusic = "Losowo",
        listenTogether = "Słuchaj razem",
        searchPlaceholder = "Szukaj utworów, albumów, wykonawców…",
        settingsTitle = "Ustawienia",
        settingsSubtitle = "Biblioteka, sortowanie, teksty offline i pamięć",
        statsTitle = "Statystyki słuchania",
        statsSubtitle = "Czas, top utwory, wykonawcy i albumy według okresu",
        lyricsPreloadTitle = "Teksty utworów",
        lyricsClearCacheButton = "Usuń zapisane teksty",
        queueLabel = "Kolejka",
        lyricsLabel = "Tekst utworu",
        syncedBadge = "Zsynchronizowany",
        unsyncedBadge = "Zwykły tekst",
        addToPlaylistTitle = "Dodaj do playlisty",
        createNewPlaylist = "Utwórz nową playlistę",
        alreadyInPlaylist = "Już na playliście",
        removeFromPlaylist = "Usuń z playlisty",
        skipDuplicatesWarningTitle = "Wykryto duplikaty na playliście",
        skipDuplicatesAction = "Pomiń powtórzone",
        cancelAction = "Anuluj",
        selectAll = "Zaznacz wszystko",
        reset = "Resetuj",
        tracksPlurals = plPlurals.tracks,
        albumsPlurals = plPlurals.albums,
        artistsPlurals = plPlurals.artists,
        playlistsPlurals = plPlurals.playlists,
        secondsPlurals = plPlurals.seconds,
        minutesPlurals = plPlurals.minutes,
        daysPlurals = plPlurals.days,
        filesPlurals = plPlurals.files,
        peersPlurals = plPlurals.peers
    )

    AppLanguage.PT -> AppStrings(
        language = lang,
        appTitle = "Música",
        shuffleMusic = "Aleatório",
        listenTogether = "Ouvir Juntos",
        searchPlaceholder = "Pesquisar faixas, álbuns, artistas…",
        settingsTitle = "Configurações",
        settingsSubtitle = "Biblioteca, ordenação, letras offline e cache",
        statsTitle = "Estatísticas de reprodução",
        statsSubtitle = "Tempo, top faixas, artistas e álbuns por período",
        lyricsPreloadTitle = "Letras das músicas",
        lyricsClearCacheButton = "Excluir letras salvas",
        queueLabel = "Fila",
        lyricsLabel = "Letra",
        syncedBadge = "Sincronizada",
        unsyncedBadge = "Letra simples",
        addToPlaylistTitle = "Adicionar à playlist",
        createNewPlaylist = "Criar nova playlist",
        alreadyInPlaylist = "Já na playlist",
        removeFromPlaylist = "Remover da playlist",
        skipDuplicatesWarningTitle = "Faixas duplicadas encontradas",
        skipDuplicatesAction = "Ignorar duplicadas",
        cancelAction = "Cancelar",
        selectAll = "Selecionar tudo",
        reset = "Redefinir",
        tracksPlurals = PluralForms(one = "%1\$d faixa", many = "%1\$d de faixas", other = "%1\$d faixas"),
        albumsPlurals = PluralForms(one = "%1\$d álbum", many = "%1\$d de álbuns", other = "%1\$d álbuns"),
        artistsPlurals = PluralForms(one = "%1\$d artista", many = "%1\$d de artistas", other = "%1\$d artistas"),
        playlistsPlurals = PluralForms(one = "%1\$d playlist", many = "%1\$d de playlists", other = "%1\$d playlists"),
        secondsPlurals = PluralForms(one = "%1\$d s", many = "%1\$d s", other = "%1\$d s"),
        minutesPlurals = PluralForms(one = "%1\$d min", many = "%1\$d min", other = "%1\$d min"),
        daysPlurals = PluralForms(one = "%1\$d dia", many = "%1\$d de dias", other = "%1\$d dias"),
        filesPlurals = PluralForms(one = "%1\$d arquivo", many = "%1\$d de arquivos", other = "%1\$d arquivos"),
        peersPlurals = PluralForms(one = "%1\$d participante", many = "%1\$d de participantes", other = "%1\$d participantes")
    )

    AppLanguage.KO -> AppStrings(
        language = lang,
        appTitle = "뮤직",
        shuffleMusic = "셔플",
        listenTogether = "함께 듣기",
        searchPlaceholder = "곡, 앨범, 아티스트 검색…",
        settingsTitle = "설정",
        settingsSubtitle = "라이브러리, 정렬, 오프라인 가사 및 캐시",
        statsTitle = "감상 통계",
        statsSubtitle = "기간별 감상 시간, 인기 곡, 아티스트 및 앨범",
        lyricsPreloadTitle = "노래 가사",
        lyricsClearCacheButton = "저장된 가사 삭제",
        queueLabel = "재생 대기열",
        lyricsLabel = "가사",
        syncedBadge = "동기화됨",
        unsyncedBadge = "일반 가사",
        addToPlaylistTitle = "플레이리스트에 추가",
        createNewPlaylist = "새 플레이리스트 만들기",
        alreadyInPlaylist = "이미 추가됨",
        removeFromPlaylist = "플레이리스트에서 제거",
        skipDuplicatesWarningTitle = "중복된 곡 감지됨",
        skipDuplicatesAction = "중복 건너뛰기",
        cancelAction = "취소",
        selectAll = "전체 선택",
        reset = "초기화",
        tracksPlurals = PluralForms(other = "%1\$d곡"),
        albumsPlurals = PluralForms(other = "앨범 %1\$d장"),
        artistsPlurals = PluralForms(other = "아티스트 %1\$d명"),
        playlistsPlurals = PluralForms(other = "플레이리스트 %1\$d개"),
        secondsPlurals = PluralForms(other = "%1\$d초"),
        minutesPlurals = PluralForms(other = "%1\$d분"),
        daysPlurals = PluralForms(other = "%1\$d일"),
        filesPlurals = PluralForms(other = "파일 %1\$d개"),
        peersPlurals = PluralForms(other = "참여자 %1\$d명")
    )
}

val LocalAppStrings = staticCompositionLocalOf { stringsForLanguage(AppLanguage.RU) }
